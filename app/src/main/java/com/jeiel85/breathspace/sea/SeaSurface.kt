package com.jeiel85.breathspace.sea

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import com.jeiel85.breathspace.session.Beat
import com.jeiel85.breathspace.session.Light
import com.jeiel85.breathspace.session.Mood
import com.jeiel85.breathspace.session.Trace
import java.util.Calendar
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.exp
import kotlin.math.sin

/** 화면 뒤에 늘 깔려 있는 바다. 보일 때만 그린다. */
@SuppressLint("ViewConstructor")
class SeaSurface(context: Context, private val onFail: () -> Unit) : GLSurfaceView(context), GLSurfaceView.Renderer, Choreographer.FrameCallback {
    /** 숨을 이끄는 쪽. 지금(ms)과 지난 장면부터의 시간(초)을 받는다. 바꾸면 1초쯤에 걸쳐 새 숨으로 옮겨 간다. */
    @Volatile var lead: (Long, Float) -> Beat = { _, _ -> Beat(0.5f, Light(2.1f, 0f)) }
        set(value) { field = value; changed = SystemClock.elapsedRealtime() }
    /** 몇째 해파리인지. 넘기는 중에는 소수. */
    @Volatile var page = 0f
    @Volatile var depth = 0f
    @Volatile var show = 1f
    @Volatile var veil = 0f
    @Volatile var near = false
    /** 해파리를 화면 가운데로 내리는 정도. 숨 쉬는 동안에는 글이 적어 1로 둔다. */
    @Volatile var middle = 0f
    @Volatile var seeds: List<Pair<Long, Mood>> = emptyList()
        set(value) { field = value; stale = true }

    private val prefs = context.getSharedPreferences("sea", Context.MODE_PRIVATE)
    private val renderer = SeaRenderer(context.assets)
    private val jellies = Jelly.load(context.assets)
    private val waters = Water.load(context.assets)
    private val trace = Trace(0.5f)
    private val history = FloatArray(66)
    @Volatile private var changed = 0L
    /** 무리를 다시 모아야 하는지. [crowd]는 그리는 스레드만 만지고, 다른 스레드는 이 표시만 남긴다. */
    @Volatile private var stale = true
    private var crowd = Crowd()
    private var crowdNear = false
    private var open = 0.5f; private var time = 0f; private var last = 0L; private var fall = 0f
    private var nowDepth = 0f; private var nowShow = 1f; private var nowVeil = 0f; private var nowPage = -1f; private var gather = 0f; private var nowMiddle = 0f
    private var broken = false; private var running = false; private var made = false
    private var slow = 0f; private var counted = 0; private var tick = 0L

    init {
        setEGLContextClientVersion(3); setEGLConfigChooser(8, 8, 8, 0, 0, 0); preserveEGLContextOnPause = true
        renderer.quality = Quality.entries[prefs.getInt("quality", 0).coerceIn(0, Quality.entries.lastIndex)]
        setRenderer(this); renderMode = RENDERMODE_WHEN_DIRTY
    }

    override fun onResume() { super.onResume(); last = 0; running = true; beat() }
    override fun onPause() { running = false; Choreographer.getInstance().removeFrameCallback(this); super.onPause() }

    /** 그릴 판이 생긴 뒤에만 화면 갱신을 따라간다. */
    private fun beat() {
        if (!running || !made) return
        Choreographer.getInstance().removeFrameCallback(this); Choreographer.getInstance().postFrameCallback(this)
    }

    override fun doFrame(nanos: Long) {
        if (!running) return
        Choreographer.getInstance().postFrameCallback(this)
        // 120Hz 화면에서도 초당 60장을 넘기지 않는다. 숨은 느려서 더 그려도 달라 보이지 않는다.
        if (nanos - tick >= 15_000_000L) { tick = nanos; requestRender() }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) { try { renderer.start(); post { made = true; beat() } } catch (e: IllegalStateException) { fail(e) } }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) { stale = true; if (!broken) try { renderer.resize(width, height) } catch (e: IllegalStateException) { fail(e) } }

    override fun onDrawFrame(gl: GL10?) {
        if (broken) return
        val at = SystemClock.elapsedRealtimeNanos()
        val dt = if (last == 0L) 0.016f else ((at - last) / 1e9f).coerceAtMost(0.25f)
        last = at; time = (time + dt) % 3600f
        val ms = at / 1_000_000
        val beat = lead(ms, dt)
        // 이끄는 쪽이 막 바뀌었으면 천천히 따라붙는다.
        val fresh = ((ms - changed) / 1400f).coerceIn(0f, 1f)
        open += (beat.open - open) * (1 - exp(-dt * (2.2f + 60f * fresh * fresh * fresh)))
        trace.put(time, open)
        if (time < 5f && trace.at(0f) == 0.5f && nowPage < 0) nowPage = page
        fun ease(from: Float, to: Float, rate: Float) = from + (to - from) * (1 - exp(-dt * rate))
        nowPage = ease(nowPage, page, 9f); nowDepth = ease(nowDepth, depth, 1.1f); nowShow = ease(nowShow, show, 2.4f); nowVeil = ease(nowVeil, veil, 6f); nowMiddle = ease(nowMiddle, middle, 1.6f)
        fall -= dt * nowDepth * 0.30f
        if (stale || crowdNear != near) {
            // 기록 화면으로 오갈 때는 흩어졌다가 새 자리에 모인다.
            gather = ease(gather, -0.05f, 5f)
            if (gather <= 0.02f || stale) {
                stale = false; gather = 0f
                val all = seeds; crowdNear = near
                crowd = Crowd.of(all.map { it.first }, all.map { jellies.getValue(it.second).body }, renderer.frame, crowdNear)
            }
        } else gather = ease(gather, 1f, 1.3f)
        val mates = crowd.let { c -> Crowd(c.at, FloatArray(c.hue.size) { if (it % 4 == 3) c.hue[it] else c.hue[it] * gather * (1 - 0.55f * nowMiddle) }, c.count) }
        val pages = Mood.pages; val i = nowPage.toInt().coerceIn(0, pages.lastIndex); val f = (nowPage - i).coerceIn(0f, 1f)
        val jelly = jellies.getValue(pages[i]).let { a -> if (f > 0.001f) a.toward(jellies.getValue(pages[(i + 1).coerceAtMost(pages.lastIndex)]), f) else a }
        val rise = (1 - nowShow) * 2.6f
        trace.history(time, history); if (rise > 0.001f) for (k in 0 until 33) history[k * 2 + 1] += rise * exp(-k * 0.02f)
        renderer.frame.look = HIGH + 0.42f * nowMiddle
        renderer.draw(
            SeaScene(
                jelly, Water.at(waters, hour()).sunk(nowDepth), history, beat.light, 30f + time, yaw = 0.5f + nowPage * 0.55f + 0.10f * sin(time * 0.11f), pitch = -0.20f + 0.05f * sin(time * 0.083f),
                show = nowShow, aura = 0.8f + 0.9f * nowDepth, veil = nowVeil, fall = fall, crowd = mates, sway = 0.05f * (nowPage - 2) + 0.05f * sin(time * 0.11f),
            ),
        )
        watch(dt)
    }

    private fun hour(): Float = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) + it.get(Calendar.MINUTE) / 60f }

    /** 초당 40장을 채우지 못하는 때가 이어지면 품을 한 단계 줄이고, 다음에도 그대로 쓴다. */
    private fun watch(dt: Float) {
        if (dt > 0.2f) return
        slow += dt; counted++
        if (counted < 90) return
        val mean = slow / counted; slow = 0f; counted = 0
        if (mean > 0.025f && renderer.quality != Quality.entries.last()) {
            renderer.quality = Quality.entries[renderer.quality.ordinal + 1]; prefs.edit().putInt("quality", renderer.quality.ordinal).apply()
            Log.i("Sea", "한 장에 ${(mean * 1000).toInt()}ms라 ${renderer.quality}로 줄임")
        }
    }

    private fun fail(e: Exception) { broken = true; Log.e("Sea", "이 기기에서 바다를 그리지 못함", e); post(onFail) }
}
