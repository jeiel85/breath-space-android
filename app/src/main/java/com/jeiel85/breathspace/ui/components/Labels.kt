package com.jeiel85.breathspace.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jeiel85.breathspace.R
import com.jeiel85.breathspace.session.BreathingPattern
import com.jeiel85.breathspace.session.Mood
import com.jeiel85.breathspace.session.MoodAfter

fun Mood.labelRes(): Int = when (this) {
    Mood.CALM -> R.string.mood_option_1
    Mood.TENSE -> R.string.mood_option_2
    Mood.TIRED -> R.string.mood_option_3
    Mood.BUSY_MIND -> R.string.mood_option_4
    Mood.UNSURE -> R.string.mood_option_5
}

fun MoodAfter.labelRes(): Int = when (this) {
    MoodAfter.CALM -> R.string.mood_after_option_1
    MoodAfter.LIGHTER -> R.string.mood_after_option_2
    MoodAfter.SAME -> R.string.mood_after_option_3
    MoodAfter.UNSURE -> R.string.mood_after_option_4
}

fun BreathingPattern.nameRes(): Int = when (this) {
    BreathingPattern.STANDARD -> R.string.pattern_standard
    BreathingPattern.LONG_EXHALE -> R.string.pattern_long_exhale
    BreathingPattern.EVEN -> R.string.pattern_even
    BreathingPattern.BOX -> R.string.pattern_box
}

/** "In 4 s · Out 8 s" style summary built from the pattern's own numbers. */
@Composable
fun patternDetail(pattern: BreathingPattern): String = when {
    pattern.holdFullSeconds > 0 && pattern.holdEmptySeconds > 0 -> stringResource(
        R.string.pattern_detail_box,
        pattern.inhaleSeconds,
        pattern.holdFullSeconds,
        pattern.exhaleSeconds,
        pattern.holdEmptySeconds
    )
    pattern.holdFullSeconds > 0 -> stringResource(
        R.string.pattern_detail_hold,
        pattern.inhaleSeconds,
        pattern.holdFullSeconds,
        pattern.exhaleSeconds
    )
    else -> stringResource(R.string.pattern_detail_simple, pattern.inhaleSeconds, pattern.exhaleSeconds)
}

/** Label for a stored "before" mood. Values no version of the app wrote are shown as they are. */
@Composable
fun moodBeforeLabel(stored: String): String {
    val mood = Mood.fromStored(stored)
    return if (mood != null) stringResource(mood.labelRes()) else stored
}

@Composable
fun moodAfterLabel(stored: String): String {
    val mood = MoodAfter.fromStored(stored)
    return if (mood != null) stringResource(mood.labelRes()) else stored
}

@Composable
fun formatDuration(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return if (minutes > 0) {
        stringResource(R.string.stats_unit_min_sec, minutes, seconds)
    } else {
        stringResource(R.string.stats_unit_sec, seconds)
    }
}
