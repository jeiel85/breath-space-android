package com.jeiel85.breathspace.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BreathTest {
    @Test fun `부푼 정도는 어느 단계에서도 뚝 끊기지 않는다`() {
        for (p in BreathingPattern.entries) {
            var before = Breath.open(p.stateAt(0))
            for (t in 0..p.cycleMillis * 2 step 20) { val o = Breath.open(p.stateAt(t)); assertTrue("$p $t: $before → $o", kotlin.math.abs(o - before) < 0.012f); assertTrue(o in 0f..1f); before = o }
        }
    }

    @Test fun `들숨에는 빛이 위로 모이고 날숨에는 아래로 흐른다`() {
        val p = BreathingPattern.LONG_EXHALE
        assertTrue(Breath.light(p.stateAt(500)).at > Breath.light(p.stateAt(3500)).at)
        assertTrue(Breath.light(p.stateAt(4500)).at < Breath.light(p.stateAt(11500)).at)
    }

    @Test fun `남은 초를 끝까지 센다`() {
        val p = BreathingPattern.STANDARD
        assertEquals(listOf(4, 3, 2, 1, 2, 1, 6, 5, 4, 3, 2, 1), (0 until 12).map { Breath.count(p, p.stateAt(it * 1000L + 10)) })
    }

    @Test fun `숨쉬기는 늘 날숨 끝에서 끝난다`() {
        assertEquals(60_000, Session(Mood.CALM, 60).total); assertEquals(60_000, Session(Mood.TIRED, 60).total)
        assertEquals("16초짜리 숨은 네 번", 64_000, Session(Mood.BUSY_MIND, 60).total); assertEquals(192_000, Session(Mood.BUSY_MIND, 180).total)
        assertEquals("내 숨은 고른 시간 그대로", 60_000, Session(Mood.OWN, 60).total)
    }

    @Test fun `멈춘 동안은 시간이 가지 않는다`() {
        val s = Session(Mood.CALM, 60); assertEquals(0, s.elapsed(5_000)); s.resume(10_000); assertEquals(7_000, s.elapsed(17_000))
        s.pause(17_000); assertEquals(7_000, s.elapsed(90_000)); assertFalse(s.done(90_000)); s.resume(100_000); assertEquals(8_000, s.elapsed(101_000))
        assertTrue(s.done(153_000)); assertEquals(5, s.breaths(153_000)); assertEquals("끝난 뒤에는 넘치지 않는다", 60_000, s.elapsed(900_000))
    }

    @Test fun `끝난 순간에도 마지막 날숨에 머문다`() {
        val s = Session(Mood.CALM, 60); s.resume(0); assertEquals(BreathPhase.EXHALE, s.state(60_000)!!.phase); assertTrue(Breath.open(s.state(60_000)!!) < 0.01f)
    }

    @Test fun `가라앉았다가 떠오른다`() {
        val s = Session(Mood.CALM, 60); s.resume(0); assertEquals(0f, s.depth(0), 0.01f); assertEquals(1f, s.depth(30_000), 0.01f); assertEquals(0f, s.depth(60_000), 0.01f)
    }

    @Test fun `내 숨은 누른 시간과 뗀 시간을 잰다`() {
        val o = OwnBreath(); var t = 0L
        repeat(3) { o.press(t); t += 3_000; o.release(t); t += 5_000 }; o.press(t)
        assertEquals(3, o.count); assertEquals(3f, o.inhaleSeconds, 0.01f); assertEquals(5f, o.exhaleSeconds, 0.01f)
    }

    @Test fun `손이 떨려 잠깐 뗀 것은 숨으로 세지 않는다`() {
        val o = OwnBreath(); o.press(0); o.release(2_000); o.press(2_100); o.release(4_000); o.press(8_000); assertEquals(1, o.count)
    }

    @Test fun `누르면 부풀고 떼면 오므라든다`() {
        val o = OwnBreath(); o.press(0); repeat(240) { o.step(1 / 60f) }; assertTrue("4초면 거의 가득 ${o.open}", o.open > 0.95f)
        o.release(4_000); repeat(360) { o.step(1 / 60f) }; assertTrue("6초면 거의 빈다 ${o.open}", o.open < 0.05f)
    }

    @Test fun `내 숨은 들이마시는 도중에 끝나지 않는다`() {
        val s = Session(Mood.OWN, 60); s.resume(0); s.own!!.press(58_000); assertFalse(s.done(61_000)); s.own!!.release(61_500); assertTrue(s.done(61_500)); assertNull(s.state(1_000))
    }

    @Test fun `멈춰 있던 시간은 내 날숨 길이에 들어가지 않는다`() {
        val s = Session(Mood.OWN, 60); val o = s.own!!; s.resume(0)
        o.press(0); o.release(3_000); o.press(8_000); o.release(11_000); s.pause(12_000); s.resume(312_000)
        o.press(313_000); o.release(316_000); o.press(321_000)
        assertEquals(2, o.count); assertEquals(5f, o.exhaleSeconds, 0.01f); assertEquals(3f, o.inhaleSeconds, 0.01f)
        s.pause(322_000); assertFalse("누른 채로 멈춰도 들숨이 남지 않는다", o.inhaling)
    }

    @Test fun `지난 숨을 되짚는다`() {
        val t = Trace(0f); for (i in 0..600) t.put(i / 60f, i / 600f)
        assertEquals(0.5f, t.at(5f), 0.005f); assertEquals(1f, t.at(20f), 0.001f); assertEquals("그보다 앞은 처음 값", 0f, t.at(-3f), 0.001f)
        val h = t.history(10f); assertEquals(1f, h[0], 0.01f); assertEquals(1f - 0.12f / 10 * 10, h[20], 0.01f); assertEquals(0.34f * (0.5f - 0.95f), h[1], 0.01f)
    }

    @Test fun `넘겨 보는 다섯 해파리는 저마다 다른 숨이다`() {
        assertEquals(5, Mood.pages.map { it.pattern }.toSet().size); assertNull(Mood.OWN.pattern); assertEquals(Mood.OWN, Mood.fromStored("own"))
    }
}
