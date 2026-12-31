package com.jeiel85.breathspace.sea

import android.content.res.AssetManager
import android.opengl.GLES30.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ceil
import kotlin.math.roundToInt

/** 그리는 품. 기기가 버거워하면 한 단계씩 내린다. */
enum class Quality(val scale: Float) { FINE(1f), GOOD(0.8f), LIGHT(0.62f) }

/**
 * 바다와 해파리를 그린다. OpenGL ES 3.0이 붙은 스레드라면 어디서나 쓸 수 있다.
 * 순서: 물 → 먼 해파리 → 떠다니는 알갱이 → 앞의 해파리(뒷갓, 촉수, 입팔, 속갓, 앞갓) → 번지는 빛과 흐림.
 * tools/sea/preview.js가 같은 셰이더를 같은 순서로 그린다. 한쪽을 고치면 다른 쪽도 고친다.
 */
class SeaRenderer(private val assets: AssetManager) {
    private class Program(val id: Int) {
        private val at = HashMap<String, Int>()
        fun loc(name: String) = at.getOrPut(name) { glGetUniformLocation(id, name) }
        fun set(name: String, v: Float) = glUniform1f(loc(name), v)
        fun set(name: String, v: Int) = glUniform1i(loc(name), v)
        fun set(name: String, a: Float, b: Float) = glUniform2f(loc(name), a, b)
        fun set(name: String, a: Float, b: Float, c: Float, d: Float) = glUniform4f(loc(name), a, b, c, d)
        fun set2(name: String, v: FloatArray) = glUniform2fv(loc(name), v.size / 2, v, 0)
        fun set3(name: String, v: FloatArray, at: Int) = glUniform3f(loc(name), v[at], v[at + 1], v[at + 2])
        fun set4(name: String, v: FloatArray) = glUniform4fv(loc(name), v.size / 4, v, 0)
    }

    /** 가로 [a]칸 세로 [b]칸의 그물을 [n]장 이어 붙인 것. */
    private class Mesh(n: Int, a: Int, b: Int, place: (Int, Float, Float) -> FloatArray) {
        val each = a * b * 6
        private val v: Int; private val i: Int

        init {
            val points = ByteBuffer.allocateDirect(n * (a + 1) * (b + 1) * 12).order(ByteOrder.nativeOrder()).asFloatBuffer()
            val order = ByteBuffer.allocateDirect(n * each * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
            for (k in 0 until n) {
                val o = k * (a + 1) * (b + 1)
                for (y in 0..b) for (x in 0..a) points.put(place(k, x / a.toFloat(), y / b.toFloat()))
                for (y in 0 until b) for (x in 0 until a) { val p = o + y * (a + 1) + x; for (q in intArrayOf(p, p + 1, p + a + 1, p + 1, p + a + 2, p + a + 1)) order.put(q.toShort()) }
            }
            points.position(0); order.position(0)
            val ids = IntArray(2); glGenBuffers(2, ids, 0); v = ids[0]; i = ids[1]
            glBindBuffer(GL_ARRAY_BUFFER, v); glBufferData(GL_ARRAY_BUFFER, points.capacity() * 4, points, GL_STATIC_DRAW)
            glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, i); glBufferData(GL_ELEMENT_ARRAY_BUFFER, order.capacity() * 2, order, GL_STATIC_DRAW)
        }

        fun draw(sheets: Int = 1, copies: Int = 1) {
            glBindBuffer(GL_ARRAY_BUFFER, v); glEnableVertexAttribArray(0); glVertexAttribPointer(0, 3, GL_FLOAT, false, 0, 0)
            glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, i); glDrawElementsInstanced(GL_TRIANGLES, sheets * each, GL_UNSIGNED_SHORT, 0, copies)
        }
    }

    private class Target(val tex: Int, val fbo: Int, val w: Int, val h: Int)

    private lateinit var bell: Program; private lateinit var tent: Program; private lateinit var arm: Program
    private lateinit var mote: Program; private lateinit var water: Program; private lateinit var final: Program
    private lateinit var dome: Mesh; private lateinit var small: Mesh; private lateinit var strands: Mesh; private lateinit var silks: Mesh; private lateinit var quad: Mesh
    private var canvas: Target? = null
    private var width = 0; private var height = 0
    private var deep = false

    var quality = Quality.FINE
        set(value) { if (field != value) { field = value; if (width > 0) resize(width, height) } }
    lateinit var frame: Frame private set

    /** 문맥이 새로 생길 때마다 부른다. 셰이더가 안 되는 기기에서는 예외를 낸다. */
    fun start() {
        canvas = null; width = 0
        val extensions = glGetString(GL_EXTENSIONS).orEmpty()
        val version = IntArray(2).also { glGetIntegerv(GL_MAJOR_VERSION, it, 0); glGetIntegerv(GL_MINOR_VERSION, it, 1) }
        deep = version[0] > 3 || version[0] == 3 && version[1] >= 2 || "EXT_color_buffer_half_float" in extensions || "EXT_color_buffer_float" in extensions
        bell = program("bell.vert", "bell.frag"); tent = program("tent.vert", "tent.frag"); arm = program("arm.vert", "arm.frag")
        mote = program("mote.vert", "mote.frag"); water = program("quad.vert", "water.frag"); final = program("quad.vert", "final.frag")
        dome = Mesh(1, 128, 40) { _, x, y -> floatArrayOf(x, y, 0f) }; small = Mesh(1, 40, 14) { _, x, y -> floatArrayOf(x, y, 0f) }
        strands = Mesh(96, 1, 48) { k, x, y -> floatArrayOf(k.toFloat(), y, x * 2 - 1) }; silks = Mesh(6, 10, 180) { k, x, y -> floatArrayOf(k.toFloat(), y, x * 2 - 1) }
        quad = Mesh(1, 1, 1) { _, x, y -> floatArrayOf(x * 2 - 1, y * 2 - 1, 0f) }
        glDisable(GL_DEPTH_TEST)
    }

    fun resize(w: Int, h: Int) {
        width = w; height = h; frame = Frame(w, h)
        canvas?.let { glDeleteTextures(1, intArrayOf(it.tex), 0); glDeleteFramebuffers(1, intArrayOf(it.fbo), 0) }
        val fit = minOf(1f, 1440f / minOf(w, h)) * quality.scale
        canvas = target((w * fit).roundToInt().coerceAtLeast(2), (h * fit).roundToInt().coerceAtLeast(2))
    }

    fun draw(s: SeaScene, output: Int = 0) {
        val to = canvas ?: return
        val j = s.jelly.v; val w = s.water.v
        fun use(p: Program, crowd: Boolean = false) {
            glUseProgram(p.id)
            p.set("uRes", to.w.toFloat(), to.h.toFloat()); p.set("uProj", frame.px, frame.py); p.set("uTime", s.time); p.set("uCam", if (crowd) s.sway else s.yaw, s.pitch, DIST, frame.look)
            p.set2("uHist[0]", s.history)
            p.set4("uBell", s.jelly.part(Jelly.BELL, 4)); p.set4("uForm", s.jelly.part(Jelly.FORM, 4)); p.set4("uArm", s.jelly.part(Jelly.ARM, 4))
            if (crowd) { p.set("uTent", 1.5f, 0.012f, 0.08f, 0.8f); p.set("uPulse", 0f, 0f, FAR_STRANDS.toFloat(), 4f) }
            else { p.set4("uTent", s.jelly.part(Jelly.TENT, 4)); p.set("uPulse", s.light.at, s.light.strength, j[Jelly.COUNT], j[Jelly.ARMS]) }
            p.set3("uBody", j, Jelly.BODY); p.set3("uRim", j, Jelly.RIM); p.set3("uHeart", j, Jelly.HEART)
            p.set3("uTop", w, 0); p.set3("uMid", w, 3); p.set3("uDeep", w, 6); p.set("uSea", w[9], 0.2f, w[10], w[11])
            p.set("uShow", s.show); p.set("uCrowd", if (crowd) 1 else 0)
            if (crowd) { p.set4("uMate[0]", s.crowd.at); p.set4("uHue[0]", s.crowd.hue) }
        }
        glBindFramebuffer(GL_FRAMEBUFFER, to.fbo); glViewport(0, 0, to.w, to.h); glDisable(GL_BLEND); glDisable(GL_CULL_FACE)
        use(water); water.set("uHeartAt", 0f, frame.heart(s.pitch)); water.set("uAura", s.aura * s.show); quad.draw()
        glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
        if (s.crowd.count > 0) {
            use(tent, true); strands.draw(FAR_STRANDS, s.crowd.count)
            use(bell, true); bell.set("uInner", 0f); small.draw(1, s.crowd.count)
        }
        use(mote); mote.set("uFall", s.fall); glDisableVertexAttribArray(0); glDrawArrays(GL_POINTS, 0, MOTES)
        if (s.show > 0.004f) {
            glEnable(GL_CULL_FACE); glCullFace(GL_FRONT); use(bell); bell.set("uInner", 0f); dome.draw(); glDisable(GL_CULL_FACE)
            use(tent); strands.draw(ceil(j[Jelly.COUNT]).toInt().coerceIn(1, 96))
            use(arm); silks.draw(ceil(j[Jelly.ARMS]).toInt().coerceIn(1, 6))
            use(bell); bell.set("uInner", 1f); dome.draw()
            glEnable(GL_CULL_FACE); glCullFace(GL_BACK); bell.set("uInner", 0f); dome.draw(); glDisable(GL_CULL_FACE)
        }
        glDisable(GL_BLEND)
        glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, to.tex); glGenerateMipmap(GL_TEXTURE_2D)
        glBindFramebuffer(GL_FRAMEBUFFER, output); glViewport(0, 0, width, height)
        use(final); final.set("uImage", 0); final.set("uVeil", s.veil); final.set("uLift", 0f); quad.draw()
    }

    private fun target(w: Int, h: Int): Target {
        val tex = IntArray(1).also { glGenTextures(1, it, 0) }[0]; val fbo = IntArray(1).also { glGenFramebuffers(1, it, 0) }[0]
        glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, tex)
        glTexStorage2D(GL_TEXTURE_2D, 32 - Integer.numberOfLeadingZeros(maxOf(w, h)), if (deep) GL_RGBA16F else GL_RGBA8, w, h)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        glBindFramebuffer(GL_FRAMEBUFFER, fbo); glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, tex, 0)
        check(glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE) { "그릴 판을 만들지 못함" }
        return Target(tex, fbo, w, h)
    }

    private fun program(vert: String, frag: String): Program {
        fun read(name: String) = assets.open("sea/$name").bufferedReader().use { it.readText() }
        val head = "#version 300 es\nprecision highp float;precision highp int;precision highp sampler2D;\n" + read("common.glsl") + read("body.glsl")
        fun shader(type: Int, name: String): Int {
            val id = glCreateShader(type); glShaderSource(id, head + read(name)); glCompileShader(id)
            check(IntArray(1).also { glGetShaderiv(id, GL_COMPILE_STATUS, it, 0) }[0] == GL_TRUE) { "$name: ${glGetShaderInfoLog(id)}" }
            return id
        }
        val id = glCreateProgram(); glAttachShader(id, shader(GL_VERTEX_SHADER, vert)); glAttachShader(id, shader(GL_FRAGMENT_SHADER, frag)); glLinkProgram(id)
        check(IntArray(1).also { glGetProgramiv(id, GL_LINK_STATUS, it, 0) }[0] == GL_TRUE) { "$vert+$frag: ${glGetProgramInfoLog(id)}" }
        return Program(id)
    }

    private companion object { const val FAR_STRANDS = 24; const val MOTES = 260 }
}
