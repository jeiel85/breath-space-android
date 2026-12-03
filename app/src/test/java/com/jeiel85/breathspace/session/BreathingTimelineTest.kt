package com.jeiel85.breathspace.session

import org.junit.Assert.assertEquals
import org.junit.Test

class BreathingTimelineTest {
    @Test
    fun elapsedFollowsTheClockNotTheTickCount() {
        // 60 s session started at t=1000: after 30 s of wall time it is exactly half way,
        // however many (late) ticks happened in between.
        assertEquals(30_000L, BreathingTimeline.elapsedMillis(0L, 1_000L, 31_000L, 60_000L))
    }

    @Test
    fun resumedSegmentAddsToBankedTime() {
        // 20 s ran before a pause; the resumed segment started at t=5000 and 10 s have passed.
        assertEquals(30_000L, BreathingTimeline.elapsedMillis(20_000L, 5_000L, 15_000L, 60_000L))
    }

    @Test
    fun clampsAtSessionLength() {
        assertEquals(60_000L, BreathingTimeline.elapsedMillis(0L, 0L, 90_000L, 60_000L))
    }

    @Test
    fun clockBeforeSegmentStartDoesNotGoBackwards() {
        assertEquals(20_000L, BreathingTimeline.elapsedMillis(20_000L, 5_000L, 4_000L, 60_000L))
    }
}
