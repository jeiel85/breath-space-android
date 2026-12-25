package com.jeiel85.breathspace.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BreathingPatternTest {
    @Test
    fun eachMoodGetsItsPattern() {
        assertEquals(BreathingPattern.STANDARD, BreathingPattern.forMood(Mood.CALM))
        assertEquals(BreathingPattern.LONG_EXHALE, BreathingPattern.forMood(Mood.TENSE))
        assertEquals(BreathingPattern.EVEN, BreathingPattern.forMood(Mood.TIRED))
        assertEquals(BreathingPattern.BOX, BreathingPattern.forMood(Mood.BUSY_MIND))
        assertEquals(BreathingPattern.STANDARD, BreathingPattern.forMood(Mood.UNSURE))
        assertEquals(BreathingPattern.STANDARD, BreathingPattern.forMood(null))
    }

    @Test
    fun standardPatternKeepsTheOriginalFourTwoSixRhythm() {
        val p = BreathingPattern.STANDARD
        assertEquals(12_000L, p.cycleMillis)
        assertEquals(BreathPhaseState(BreathPhase.INHALE, 0f), p.stateAt(0L))
        assertEquals(BreathPhaseState(BreathPhase.INHALE, 0.5f), p.stateAt(2_000L))
        assertEquals(BreathPhaseState(BreathPhase.HOLD_FULL, 0f), p.stateAt(4_000L))
        assertEquals(BreathPhaseState(BreathPhase.EXHALE, 0f), p.stateAt(6_000L))
        assertEquals(BreathPhaseState(BreathPhase.EXHALE, 0.5f), p.stateAt(9_000L))
        // The next cycle starts again with the inhale.
        assertEquals(BreathPhaseState(BreathPhase.INHALE, 0.25f), p.stateAt(13_000L))
    }

    @Test
    fun longExhaleSkipsTheHoldAndExhalesTwiceAsLong() {
        val p = BreathingPattern.LONG_EXHALE
        assertEquals(12_000L, p.cycleMillis)
        assertEquals(BreathPhase.INHALE, p.stateAt(3_999L).phase)
        assertEquals(BreathPhaseState(BreathPhase.EXHALE, 0f), p.stateAt(4_000L))
        assertEquals(BreathPhaseState(BreathPhase.EXHALE, 0.5f), p.stateAt(8_000L))
        assertEquals(BreathPhase.EXHALE, p.stateAt(11_999L).phase)
        assertEquals(p.exhaleSeconds, p.inhaleSeconds * 2)
    }

    @Test
    fun evenPatternSplitsTheCycleInHalf() {
        val p = BreathingPattern.EVEN
        assertEquals(10_000L, p.cycleMillis)
        assertEquals(BreathPhase.INHALE, p.stateAt(4_999L).phase)
        assertEquals(BreathPhaseState(BreathPhase.EXHALE, 0f), p.stateAt(5_000L))
    }

    @Test
    fun boxPatternHasFourEqualSides() {
        val p = BreathingPattern.BOX
        assertEquals(16_000L, p.cycleMillis)
        assertEquals(BreathPhase.INHALE, p.stateAt(0L).phase)
        assertEquals(BreathPhase.HOLD_FULL, p.stateAt(4_000L).phase)
        assertEquals(BreathPhase.EXHALE, p.stateAt(8_000L).phase)
        assertEquals(BreathPhaseState(BreathPhase.HOLD_EMPTY, 0.5f), p.stateAt(14_000L))
        assertEquals(BreathPhase.INHALE, p.stateAt(16_000L).phase)
    }

    @Test
    fun everyMillisecondOfEveryPatternBelongsToAPhaseWithValidProgress() {
        for (p in BreathingPattern.entries) {
            var t = 0L
            while (t < p.cycleMillis * 2) {
                val s = p.stateAt(t)
                assertTrue("$p at $t ms: progress ${s.progress}", s.progress >= 0f && s.progress < 1f)
                t += 250L
            }
        }
    }

    @Test
    fun negativeElapsedTimeIsTreatedAsTheStart() {
        assertEquals(BreathPhaseState(BreathPhase.INHALE, 0f), BreathingPattern.BOX.stateAt(-500L))
    }

    @Test
    fun orbGrowsOnInhaleShrinksOnExhaleAndStaysStillOnHolds() {
        val delta = 0.0001f
        assertEquals(0.6f, BreathingPattern.orbScale(BreathPhaseState(BreathPhase.INHALE, 0f)), delta)
        assertEquals(0.8f, BreathingPattern.orbScale(BreathPhaseState(BreathPhase.INHALE, 0.5f)), delta)
        assertEquals(1.0f, BreathingPattern.orbScale(BreathPhaseState(BreathPhase.HOLD_FULL, 0.7f)), delta)
        assertEquals(0.8f, BreathingPattern.orbScale(BreathPhaseState(BreathPhase.EXHALE, 0.5f)), delta)
        assertEquals(0.6f, BreathingPattern.orbScale(BreathPhaseState(BreathPhase.HOLD_EMPTY, 0.3f)), delta)
    }

    @Test
    fun moodsResolveFromKeysAndFromLabelsStoredByOlderVersions() {
        assertEquals(Mood.TENSE, Mood.fromStored("tense"))
        assertEquals(Mood.TENSE, Mood.fromStored("조금 긴장돼요"))
        assertEquals(Mood.TENSE, Mood.fromStored("Slightly Anxious"))
        assertEquals(Mood.UNSURE, Mood.fromStored("모르겠어요"))
        assertNull(Mood.fromStored("something else"))
        assertNull(Mood.fromStored(null))

        assertEquals(MoodAfter.LIGHTER, MoodAfter.fromStored("lighter"))
        assertEquals(MoodAfter.LIGHTER, MoodAfter.fromStored("가뿐해요"))
        assertEquals(MoodAfter.UNSURE, MoodAfter.fromStored("Not Sure"))
        assertNull(MoodAfter.fromStored(""))
    }

    @Test
    fun storedKeysAreUnique() {
        assertEquals(Mood.entries.size, Mood.entries.map { it.key }.toSet().size)
        assertEquals(MoodAfter.entries.size, MoodAfter.entries.map { it.key }.toSet().size)
    }
}
