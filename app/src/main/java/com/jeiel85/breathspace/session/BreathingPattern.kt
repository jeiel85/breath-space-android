package com.jeiel85.breathspace.session

enum class BreathPhase { INHALE, HOLD_FULL, EXHALE, HOLD_EMPTY }

/** Where a session is inside one breath cycle: the phase and how far through it (0f..1f). */
data class BreathPhaseState(val phase: BreathPhase, val progress: Float)

/**
 * Breathing rhythms the session can run, in whole seconds per phase. A phase of 0 seconds is skipped.
 * Kept free of Android/Compose types so the timing can be unit tested.
 */
enum class BreathingPattern(
    val inhaleSeconds: Int,
    val holdFullSeconds: Int,
    val exhaleSeconds: Int,
    val holdEmptySeconds: Int
) {
    /** The rhythm the app has always used. */
    STANDARD(4, 2, 6, 0),

    /** Exhale twice as long as the inhale, no holds. */
    LONG_EXHALE(4, 0, 8, 0),

    /** Equal inhale and exhale, no holds. */
    EVEN(5, 0, 5, 0),

    /** Box breathing: four equal sides. */
    BOX(4, 4, 4, 4);

    val cycleMillis: Long
        get() = (inhaleSeconds + holdFullSeconds + exhaleSeconds + holdEmptySeconds) * 1000L

    fun seconds(phase: BreathPhase): Int = when (phase) {
        BreathPhase.INHALE -> inhaleSeconds
        BreathPhase.HOLD_FULL -> holdFullSeconds
        BreathPhase.EXHALE -> exhaleSeconds
        BreathPhase.HOLD_EMPTY -> holdEmptySeconds
    }

    /** A session always ends on a finished exhale: [totalMillis] rounded up to whole cycles. */
    fun whole(totalMillis: Long): Long = (totalMillis + cycleMillis - 1) / cycleMillis * cycleMillis

    fun stateAt(elapsedMillis: Long): BreathPhaseState {
        var remaining = elapsedMillis.coerceAtLeast(0L) % cycleMillis
        val phases = listOf(
            BreathPhase.INHALE to inhaleSeconds,
            BreathPhase.HOLD_FULL to holdFullSeconds,
            BreathPhase.EXHALE to exhaleSeconds,
            BreathPhase.HOLD_EMPTY to holdEmptySeconds
        )
        for ((phase, seconds) in phases) {
            val length = seconds * 1000L
            if (length == 0L) continue
            if (remaining < length) {
                return BreathPhaseState(phase, remaining.toFloat() / length.toFloat())
            }
            remaining -= length
        }
        // Unreachable: remaining is always below the sum of the phase lengths.
        return BreathPhaseState(BreathPhase.INHALE, 0f)
    }

    companion object {
        const val ORB_MIN_SCALE = 0.6f
        const val ORB_MAX_SCALE = 1.0f

        /** A null mood (nothing recognisable stored) gets the standard rhythm, like "not sure" and "calm". */
        fun forMood(mood: Mood?): BreathingPattern = when (mood) {
            Mood.TENSE -> LONG_EXHALE
            Mood.TIRED -> EVEN
            Mood.BUSY_MIND -> BOX
            Mood.CALM, Mood.UNSURE, Mood.OWN, null -> STANDARD
        }

        /** Orb size for a point in the cycle: grows on the inhale, shrinks on the exhale, still on holds. */
        fun orbScale(state: BreathPhaseState): Float {
            val range = ORB_MAX_SCALE - ORB_MIN_SCALE
            return when (state.phase) {
                BreathPhase.INHALE -> ORB_MIN_SCALE + range * state.progress
                BreathPhase.HOLD_FULL -> ORB_MAX_SCALE
                BreathPhase.EXHALE -> ORB_MAX_SCALE - range * state.progress
                BreathPhase.HOLD_EMPTY -> ORB_MIN_SCALE
            }
        }
    }
}
