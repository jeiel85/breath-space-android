package com.jeiel85.breathspace.session

/**
 * Pure timing math for a breathing session, kept free of Android/Compose types so it can be unit tested.
 */
object BreathingTimeline {
    /**
     * Elapsed session time while running: the time banked before the current running segment plus the
     * wall-clock (monotonic) time since that segment started, clamped to `0..totalMillis`.
     * Deriving it from a clock instead of summing fixed tick sizes keeps the session length exact no
     * matter how late individual frames or delays arrive.
     */
    fun elapsedMillis(
        bankedMillis: Long,
        segmentStartMillis: Long,
        nowMillis: Long,
        totalMillis: Long
    ): Long {
        val running = (nowMillis - segmentStartMillis).coerceAtLeast(0L)
        return (bankedMillis + running).coerceIn(0L, totalMillis.coerceAtLeast(0L))
    }
}
