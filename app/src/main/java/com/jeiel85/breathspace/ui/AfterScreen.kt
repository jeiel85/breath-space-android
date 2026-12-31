package com.jeiel85.breathspace.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jeiel85.breathspace.BreathViewModel
import com.jeiel85.breathspace.Done
import com.jeiel85.breathspace.Place
import com.jeiel85.breathspace.R
import com.jeiel85.breathspace.session.Beat
import com.jeiel85.breathspace.session.Breath
import com.jeiel85.breathspace.session.BreathingPattern
import com.jeiel85.breathspace.session.MoodAfter

fun nameOf(mood: MoodAfter) = when (mood) { MoodAfter.CALM -> R.string.after_calm; MoodAfter.LIGHTER -> R.string.after_lighter; MoodAfter.SAME -> R.string.after_same; MoodAfter.UNSURE -> R.string.after_unsure }

@Composable
fun span(seconds: Int): String = if (seconds >= 3600) { val m = (seconds + 30) / 60; if (m % 60 == 0) stringResource(R.string.hours, m / 60) else stringResource(R.string.hours_minutes, m / 60, m % 60) } else if (seconds < 60) stringResource(R.string.seconds, seconds) else if (seconds % 60 == 0) stringResource(R.string.minutes, seconds / 60) else stringResource(R.string.minutes_seconds, seconds / 60, seconds % 60)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AfterScreen(model: BreathViewModel, sea: Sea) {
    val held by model.done.collectAsStateWithLifecycle(); val done: Done = held ?: return
    Tune(sea, done.mood) { depth = 0f; show = 1f; veil = 0f; middle = 0f; near = false; val from = SystemClock.elapsedRealtime(); lead = { now, _ -> val s = BreathingPattern.LONG_EXHALE.stateAt(now - from); Beat(0.15f + 0.7f * Breath.open(s), Breath.light(s)) } }
    Box(Modifier.fillMaxSize().safeDrawingPadding(), if (lowScreen()) Alignment.BottomEnd else Alignment.BottomCenter) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 26.dp, top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Say(if (done.breaths > 0) stringResource(R.string.done_breaths, done.breaths) else stringResource(R.string.done_time, span(done.seconds)), Type.display, align = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Say(if (done.inhale > 0) stringResource(R.string.done_own, done.inhale, done.exhale) else stringResource(R.string.done_line, span(done.seconds)), Type.body, align = TextAlign.Center, color = Dim)
            Spacer(Modifier.height(34.dp))
            Say(stringResource(R.string.after_question), Type.body, align = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            FlowRow(Modifier.selectableGroup(), Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) { for (m in listOf(MoodAfter.CALM, MoodAfter.LIGHTER, MoodAfter.SAME)) Pick(stringResource(nameOf(m)), done.after == m) { model.feel(m) } }
            Spacer(Modifier.height(30.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { Pill(stringResource(R.string.again)) { model.start(done.mood) }; Pill(stringResource(R.string.finish)) { model.go(Place.SEA) } }
        }
    }
}
