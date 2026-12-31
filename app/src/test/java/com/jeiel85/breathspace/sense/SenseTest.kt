package com.jeiel85.breathspace.sense

import com.jeiel85.breathspace.session.Breath
import com.jeiel85.breathspace.session.BreathPhase
import com.jeiel85.breathspace.session.BreathingPattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt

class SenseTest {
    private val rate = 22050
    /** 실제로 쓰는 것처럼 숨을 따라가며 만든 소리. */
    private fun take(seconds: Int, pattern: BreathingPattern = BreathingPattern.LONG_EXHALE): FloatArray {
        val s = TideSynth(rate); val block = FloatArray(512); val out = FloatArray(seconds * rate * 2 / 512 * 512); var told: BreathPhase? = null
        for (b in 0 until out.size / 512) {
            val st = pattern.stateAt(b * 256L * 1000 / rate); s.open = Breath.open(st)
            if (st.phase != told) { told = st.phase; if (st.phase == BreathPhase.INHALE) s.inhale() else s.exhale() }
            s.render(block, 256); block.copyInto(out, b * 512)
        }
        return out
    }
    private fun loud(a: FloatArray, from: Float, to: Float): Float { var sum = 0.0; val i = (from * rate).toInt() * 2; val j = (to * rate).toInt() * 2; for (k in i until j) sum += a[k] * a[k]; return sqrt(sum / (j - i)).toFloat() }

    @Test fun `소리가 찢어지거나 튀지 않는다`() {
        val a = take(26); assertTrue("가장 큰 값 ${a.maxOf { abs(it) }}", a.maxOf { abs(it) } in 0.08f..0.90f); assertTrue(a.all { it.isFinite() })
        var jump = 0f; for (i in 2 until a.size) jump = maxOf(jump, abs(a[i] - a[i - 2])); assertTrue("이웃한 두 값의 차이 $jump", jump < 0.20f)
        System.getProperty("tide.out")?.let { File(it).writeBytes(ByteArray(a.size * 2) { i -> ((a[i / 2] * 32000).toInt() shr (i % 2 * 8)).toByte() }) }
    }

    @Test fun `숨이 움직일 때 물소리가 커지고 다 내쉬면 잦아든다`() {
        val a = take(26); val moving = loud(a, 13.4f, 14.8f); val out = loud(a, 18.5f, 21f); val rest = loud(a, 23.4f, 23.95f)
        assertTrue("들숨 $moving 끝 $rest", moving > rest * 1.25f); assertTrue("날숨 $out 끝 $rest", out > rest * 1.25f)
    }

    @Test fun `끄면 곧 조용해진다`() {
        val s = TideSynth(rate); val b = FloatArray(1024); repeat(120) { s.render(b, 512) }; s.on = false; repeat(80) { s.render(b, 512) }; assertTrue(s.silent); assertTrue(b.all { abs(it) < 0.001f })
    }

    @Test fun `진동은 들숨에 차오르고 날숨에 잦아든다`() {
        val (t, f) = Pulse.beats(BreathPhase.INHALE, 4000)!!; assertTrue(t.sum() in 3000..4000); val up = f.filter { it > 0 }; assertEquals(up.sorted(), up); assertTrue(up.last() <= 255)
        val down = Pulse.beats(BreathPhase.EXHALE, 6000)!!.second.filter { it > 0 }; assertEquals(down.sortedDescending(), down); assertNull(Pulse.beats(BreathPhase.HOLD_FULL, 2000))
        assertEquals(t.size, f.size); assertEquals(1, Pulse.beats(BreathPhase.INHALE, 60)!!.first.size / 2)
    }
}
