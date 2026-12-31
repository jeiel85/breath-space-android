package com.jeiel85.breathspace.sea

import android.content.res.AssetManager
import com.jeiel85.breathspace.session.Light
import com.jeiel85.breathspace.session.Mood
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** 해파리 한 종의 생김새. 숫자를 섞으면 한 종이 다른 종으로 이어서 바뀐다. */
class Jelly(val v: FloatArray) {
    fun part(from: Int, n: Int) = v.copyOfRange(from, from + n)
    fun toward(o: Jelly, f: Float) = Jelly(FloatArray(v.size) { v[it] + (o.v[it] - v[it]) * f })
    val body get() = part(BODY, 3)

    companion object {
        const val BELL = 0; const val FORM = 4; const val TENT = 8; const val ARM = 12; const val COUNT = 16; const val ARMS = 17
        const val BODY = 18; const val RIM = 21; const val HEART = 24

        private fun names(m: Mood) = when (m) { Mood.TENSE -> "mane"; Mood.TIRED -> "lantern"; Mood.BUSY_MIND -> "box"; Mood.OWN -> "own"; else -> "moon" }

        fun load(assets: AssetManager): Map<Mood, Jelly> {
            val all = JSONObject(assets.open("sea/species.json").bufferedReader().use { it.readText() })
            return Mood.entries.associateWith { m ->
                val o = all.getJSONObject(names(m))
                fun list(k: String) = o.getJSONArray(k).floats()
                Jelly(list("bell") + list("form") + list("tent") + list("arm") + floatArrayOf(o.getDouble("count").toFloat(), o.getDouble("arms").toFloat()) + list("body") + list("rim") + list("heart"))
            }
        }
    }
}

internal fun JSONArray.floats() = FloatArray(length()) { getDouble(it).toFloat() }

/** 때에 따른 물빛. 위, 가운데, 바닥의 빛과 빛줄기, 흐림, 떠다니는 빛. */
class Water(val v: FloatArray) {
    fun toward(o: Water, f: Float) = Water(FloatArray(v.size) { v[it] + (o.v[it] - v[it]) * f })

    /** 깊이 내려갈수록 위의 빛은 사라지고 떠다니는 빛이 살아난다. */
    fun sunk(depth: Float): Water {
        val o = v.copyOf()
        for (i in 0..2) { o[i] *= 1 - 0.80f * depth; o[i + 3] *= 1 - 0.68f * depth; o[i + 6] *= 1 - 0.55f * depth }
        o[9] *= 1 - 0.85f * depth; o[11] = maxOf(o[11], depth)
        return Water(o)
    }

    companion object {
        /** 하루의 물빛. 시각(시)과 이름. 사이는 이어서 바뀐다. */
        private val DAY = listOf(0f to "night", 4.8f to "night", 6.6f to "dawn", 8.6f to "day", 16.2f to "day", 18.4f to "dusk", 20.4f to "night", 24f to "night")

        fun load(assets: AssetManager): Map<String, Water> {
            val all = JSONObject(assets.open("sea/waters.json").bufferedReader().use { it.readText() })
            return all.keys().asSequence().associateWith { k ->
                val o = all.getJSONObject(k)
                Water(o.getJSONArray("top").floats() + o.getJSONArray("mid").floats() + o.getJSONArray("deep").floats() + floatArrayOf(o.getDouble("ray").toFloat(), o.getDouble("murk").toFloat(), o.getDouble("spark").toFloat()))
            }
        }

        fun at(waters: Map<String, Water>, hour: Float): Water {
            val h = ((hour % 24) + 24) % 24
            val i = DAY.indexOfLast { it.first <= h }.coerceIn(0, DAY.size - 2)
            val (from, a) = DAY[i]; val (to, b) = DAY[i + 1]
            return waters.getValue(a).toward(waters.getValue(b), smooth(0f, 1f, (h - from) / (to - from)))
        }
    }
}

/** 멀리 떠 있는 해파리들. 한 번 숨 쉰 것이 한 마리다. */
class Crowd(val at: FloatArray = FloatArray(MAX * 4), val hue: FloatArray = FloatArray(MAX * 4), val count: Int = 0) {
    companion object {
        const val MAX = 24

        private fun rnd(i: Int, k: Int): Float { val x = sin((i + 1) * k * 127.1) * 43758.5453; return (x - floor(x)).toFloat() }

        /**
         * [seeds]는 기록마다 다르고 늘 같은 수(그래서 볼 때마다 같은 자리에 있다), [colors]는 그때의 해파리 빛.
         * [near]이면 기록 화면처럼 가까이 모아 놓고, 아니면 앞의 해파리 뒤로 멀리 둔다.
         */
        fun of(seeds: List<Long>, colors: List<FloatArray>, frame: Frame, near: Boolean): Crowd {
            val n = minOf(seeds.size, MAX); val at = FloatArray(MAX * 4); val hue = FloatArray(MAX * 4)
            for (i in 0 until n) {
                val s = ((seeds[i] % 9973) + 9973).toInt() % 9973
                val z = if (near) 1.2f - 7.5f * (i + rnd(s, 1)) / maxOf(n, 6) else -7f - rnd(s, 1) * 12
                val far = DIST - z; val wide = far / frame.px; val high = far / frame.py
                // 고르게 흩어지도록 황금비로 옆자리를 나눈다.
                val gold = ((i * 0.618034f + 0.11f + 0.10f * rnd(s, 2)) % 1f) - 0.5f
                val rise = (i * 0.7548777f + 0.5f + 0.12f * rnd(s, 3)) % 1f
                at[i * 4] = gold * (if (near) 1.62f else 1.95f) * wide
                at[i * 4 + 1] = HIGH + (if (near) 0.60f * rise - 0.08f else 1.05f * rise - 0.50f) * high
                at[i * 4 + 2] = z; at[i * 4 + 3] = (if (near) 0.34f else 0.55f) + 0.34f * rnd(s, 4)
                for (c in 0..2) hue[i * 4 + c] = colors[i][c]
                hue[i * 4 + 3] = rnd(s, 5)
            }
            return Crowd(at, hue, n)
        }
    }
}

const val DIST = 7.4f
/** 바라보는 높이. 아래에 글이 많은 화면에서는 해파리가 위로 오도록 낮게 본다. */
const val HIGH = -0.95f

/** 화면에 맞춘 카메라. 세운 화면에서는 너비에, 눕힌 화면에서는 높이에 맞춘다. */
class Frame(width: Int, height: Int, var look: Float = HIGH) {
    val aspect = width.toFloat() / height.coerceAtLeast(1)
    val px = DIST / maxOf(1.75f, 3.0f * aspect)
    val py = px * aspect

    /** 갓이 화면의 어디쯤인지(아래가 0). */
    fun heart(pitch: Float) = 0.5f + 0.5f * (0.2f - look) * cos(pitch) * py / DIST
}

/** 그릴 한 장면. */
class SeaScene(
    val jelly: Jelly, val water: Water, val history: FloatArray, val light: Light, val time: Float,
    val yaw: Float = 0.5f, val pitch: Float = -0.20f, val show: Float = 1f, val aura: Float = 0.8f, val veil: Float = 0f, val fall: Float = 0f, val crowd: Crowd = Crowd(),
    /** 먼 무리를 보는 각도. 앞의 해파리를 돌려 보여도 무리는 제자리에 있어야 한다. */
    val sway: Float = 0f,
)

fun smooth(a: Float, b: Float, x: Float): Float = ((x - a) / (b - a)).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
