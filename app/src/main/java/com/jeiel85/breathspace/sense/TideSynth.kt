package com.jeiel85.breathspace.sense

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * 숨에 맞춰 밀려왔다 나가는 물소리와 낮은 화음. 소리 파일 없이 그 자리에서 만든다.
 * 들숨에는 물소리가 밝아지며 다가오고, 날숨에는 어두워지며 멀어진다.
 */
class TideSynth(private val rate: Int = 44100) {
    /** 부푼 정도(0..1). 숨을 그리는 쪽이 계속 고쳐 준다. */
    @Volatile var open = 0f
    /** 끄면 반 초쯤에 걸쳐 잦아든다. */
    @Volatile var on = true
    /** 단계가 바뀔 때 울릴 낮은 종소리. 다음 덩어리를 만들 때 한 번 울린다. */
    @Volatile private var ring = 0

    fun inhale() { ring = 1 }
    fun hold() { ring = 2 }
    fun exhale() { ring = 3 }

    private var slow = 0f
    private var before = 0f
    private var flow = 0f
    private var gain = 0f
    private var seed = 0x2545F491
    private val low = FloatArray(4)
    private val deep = FloatArray(2)
    private val phase = DoubleArray(NOTES.size * 2)
    private val sway = DoubleArray(NOTES.size) { it * 1.7 }
    private val bell = DoubleArray(4)
    private var bellGain = 0f
    private var bellHz = 440.0
    private val combs = Array(8) { FloatArray((COMB[it % 4] + if (it >= 4) 23 else 0) * rate / 44100) }
    private val combAt = IntArray(8)
    private val combLow = FloatArray(8)
    private val alls = Array(4) { FloatArray((ALL[it % 2] + if (it >= 2) 23 else 0) * rate / 44100) }
    private val allAt = IntArray(4)
    private val dry = FloatArray(2)

    /** 다 잦아들었는지. */
    val silent get() = !on && gain < 0.0005f

    private fun white(): Float { seed = seed xor (seed shl 13); seed = seed xor (seed ushr 17); seed = seed xor (seed shl 5); return seed / 2147483648f }

    /** 좌우를 번갈아 담는다. [out]의 앞 [frames]*2 칸을 채운다. */
    fun render(out: FloatArray, frames: Int) {
        when (ring) { 1 -> strike(587.33, 0.050f); 2 -> strike(659.26, 0.022f); 3 -> strike(440.0, 0.050f) }
        ring = 0
        val k = 1f - exp(-1f / (0.06f * rate)); val kf = 1f - exp(-1f / (0.16f * rate)); val kg = 1f - exp(-1f / ((if (on) 0.9f else 0.16f) * rate))
        // 잡음을 걸러 남는 힘은 표본 속도에 따라 달라지므로 맞춰 준다.
        val full = 2.3f * kotlin.math.sqrt(rate / 22050f)
        val decay = exp(-1f / (1.1f * rate)); val step = 2 * PI / rate
        for (i in 0 until frames) {
            slow += (open - slow) * k
            // 1초에 얼마나 부푸는지. 4초에 가득이면 0.4쯤이라 1 가까이로 키운다.
            flow += (((slow - before) * rate * 2.4f).coerceIn(-1.3f, 1.3f) - flow) * kf
            before = slow
            gain += ((if (on) 1f else 0f) - gain) * kg
            val inward = maxOf(flow, 0f); val outward = maxOf(-flow, 0f)
            val cut = 240f + 1050f * inward + 330f * outward + 360f * slow
            val a = 1f - exp(-2f * PI.toFloat() * cut / rate); val hp = 2f * PI.toFloat() * 85f / rate
            val loud = 0.045f + 0.30f * inward + 0.34f * outward
            for (c in 0..1) {
                low[c] += (white() - low[c]) * a; low[c + 2] += (low[c] - low[c + 2]) * a
                deep[c] += (low[c + 2] - deep[c]) * hp
                dry[c] = (low[c + 2] - deep[c]) * loud * full
            }
            // 화음: 부풀수록 높은 음이 하나씩 얹힌다.
            for (n in NOTES.indices) {
                sway[n] += step * (0.05 + 0.013 * n)
                val rise = ((slow * 1.25f - RISE[n]) * 3f).coerceIn(0f, 1f)
                val g = LEVEL[n] * (0.75f + 0.25f * sin(sway[n]).toFloat()) * (if (RISE[n] < 0) 1f else rise)
                for (c in 0..1) {
                    val at = n * 2 + c
                    phase[at] += step * NOTES[n] * (if (c == 0) 0.9988 else 1.0012); if (phase[at] > 2 * PI) phase[at] -= 2 * PI
                    dry[c] += sin(phase[at]).toFloat() * g
                }
            }
            bellGain *= decay
            if (bellGain > 1e-5f) {
                bell[0] += step * bellHz; bell[1] += step * bellHz * 2.003; bell[2] += step * bellHz * 1.4983
                val b = (sin(bell[0]) + 0.28 * sin(bell[1]) * bellGain * 14 + 0.18 * sin(bell[2])).toFloat() * minOf(bellGain, bellRise())
                dry[0] += b; dry[1] += b
            }
            for (c in 0..1) {
                val wet = room(dry[c] * 0.5f + dry[1 - c] * 0.12f, c)
                out[i * 2 + c] = tanh((dry[c] * 0.85f + wet * 0.55f) * 1.15f) * gain
            }
        }
    }

    private var struck = 0
    private fun strike(hz: Double, level: Float) { bellHz = hz; bellGain = level; bell.fill(0.0); struck = 0 }
    /** 종소리가 딱 하고 튀지 않게 처음 60ms를 올린다. */
    private fun bellRise(): Float { struck++; return minOf(1f, struck / (0.06f * rate)) * 0.05f }

    /** 작은 방의 울림: 빗살 넷과 고르개 둘. */
    private fun room(x: Float, c: Int): Float {
        var sum = 0f
        for (j in 0..3) {
            val n = c * 4 + j; val buf = combs[n]; val y = buf[combAt[n]]
            combLow[n] += (y - combLow[n]) * 0.42f
            buf[combAt[n]] = x + combLow[n] * 0.86f + 1e-18f
            combAt[n] = (combAt[n] + 1) % buf.size; sum += y
        }
        var y = sum * 0.25f
        for (j in 0..1) { val n = c * 2 + j; val buf = alls[n]; val d = buf[allAt[n]]; val w = y + d * 0.5f; buf[allAt[n]] = w; allAt[n] = (allAt[n] + 1) % buf.size; y = d - w * 0.5f }
        return if (abs(y) < 1e-12f) 0f else y
    }

    private companion object {
        val NOTES = doubleArrayOf(73.42, 110.0, 146.83, 220.0, 293.66, 369.99, 440.0)
        val LEVEL = floatArrayOf(0.052f, 0.040f, 0.030f, 0.022f, 0.014f, 0.010f, 0.007f)
        /** 이만큼 부풀면 들리기 시작한다. 0보다 작으면 늘 들린다. */
        val RISE = floatArrayOf(-1f, -1f, 0.10f, 0.30f, 0.52f, 0.72f, 0.88f)
        val COMB = intArrayOf(1557, 1617, 1491, 1422)
        val ALL = intArrayOf(556, 441)
    }
}
