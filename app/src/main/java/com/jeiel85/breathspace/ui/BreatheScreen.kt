package com.jeiel85.breathspace.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jeiel85.breathspace.BreathViewModel
import com.jeiel85.breathspace.Place
import com.jeiel85.breathspace.R
import com.jeiel85.breathspace.sense.Pulse
import com.jeiel85.breathspace.sense.TideSound
import com.jeiel85.breathspace.session.Breath
import com.jeiel85.breathspace.session.BreathPhase
import com.jeiel85.breathspace.session.Mood

fun clock(millis: Long): String { val s = (millis + 999) / 1000; return "%d:%02d".format(s / 60, s % 60) }

@Composable
fun BreatheScreen(model: BreathViewModel, sea: Sea) {
    val session = remember { model.session } ?: return
    val choice by model.options.choice.collectAsStateWithLifecycle()
    val context = LocalContext.current; val view = LocalView.current
    val sound = remember { TideSound(context) }; val pulse = remember { Pulse(context) }
    fun now() = SystemClock.elapsedRealtime()
    var running by remember { mutableStateOf(session.running) }
    var phase by remember { mutableStateOf<BreathPhase?>(session.state(now())?.phase) }
    var count by remember { mutableIntStateOf(0) }
    var left by remember { mutableStateOf(session.left(now())) }

    fun hush() { sound.stop(); pulse.stop() }
    fun halt() { model.pause(); running = false; hush() }
    fun carry() { model.resume(); running = true }

    Tune(sea, session) { page = Mood.pages.indexOf(session.mood).coerceAtLeast(0).toFloat(); show = 1f; veil = 0f; middle = 1f; near = false; lead = session::beat }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { if (session.running) halt() }
    DisposableEffect(running) { view.keepScreenOn = running; onDispose { view.keepScreenOn = false } }
    DisposableEffect(session) { onDispose { hush() } }
    LaunchedEffect(running, choice.sound) { if (running && choice.sound) sound.start(session.state(now())?.let(Breath::open) ?: 0f) else sound.stop() }
    LaunchedEffect(choice.touch) { if (!choice.touch) pulse.stop() }
    LaunchedEffect(session, running) {
        var told: BreathPhase? = null; var inhaling = session.own?.inhaling
        while (running) {
            withFrameMillis { }
            val t = now()
            if (session.done(t)) { hush(); model.end(); break }
            left = session.left(t); sea.depth = session.depth(t)
            val s = session.state(t)
            if (s != null) {
                sound.follow(Breath.open(s)); count = Breath.count(session.pattern!!, s); phase = s.phase
                if (told != s.phase) {
                    told = s.phase; sound.mark(s.phase)
                    val length = session.pattern.seconds(s.phase) * 1000L
                    if (choice.touch) pulse.play(s.phase, (length * (1 - s.progress)).toLong())
                }
            } else {
                val own = session.own!!; sound.follow(own.open); count = own.count
                if (inhaling != own.inhaling) { inhaling = own.inhaling; val p = if (own.inhaling) BreathPhase.INHALE else BreathPhase.EXHALE; sound.mark(p); if (choice.touch) pulse.play(p, 260) }
                phase = if (own.inhaling) BreathPhase.INHALE else if (own.count > 0 || own.open > 0.05f) BreathPhase.EXHALE else null
            }
        }
    }

    val toggle = { if (running) halt() else carry() }
    Box(
        Modifier.fillMaxSize().then(
            if (session.own == null || !running) Modifier.clickable(remember { MutableInteractionSource() }, null, onClickLabel = stringResource(if (running) R.string.pause else R.string.resume), onClick = toggle)
            else Modifier.pointerInput(session) { awaitEachGesture { awaitFirstDown(); session.own.press(now()); waitForUpOrCancellation(); session.own.release(now()) } }
                .semantics { onClick { if (session.own.inhaling) session.own.release(now()) else session.own.press(now()); true } },
        ),
    ) {
        val low = lowScreen()
        Column(Modifier.align(if (low) Alignment.CenterStart else Alignment.BottomCenter).safeDrawingPadding().padding(bottom = if (low) 0.dp else 92.dp, start = 28.dp, end = 24.dp), horizontalAlignment = if (low) Alignment.Start else Alignment.CenterHorizontally) {
            val word = when { !running -> stringResource(R.string.paused); phase == null -> stringResource(R.string.own_begin); else -> stringResource(when (phase) { BreathPhase.INHALE -> R.string.do_inhale; BreathPhase.EXHALE -> R.string.do_exhale; else -> R.string.do_hold }) }
            AnimatedContent(word, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, transitionSpec = { fadeIn(tween(500)) togetherWith fadeOut(tween(300)) }, contentAlignment = if (low) Alignment.CenterStart else Alignment.Center, label = "word") { Say(it, Type.display, align = TextAlign.Center) }
            Spacer(Modifier.height(8.dp))
            Say(if (!running) stringResource(R.string.paused_how) else if (session.own != null) (if (count > 0) stringResource(R.string.breaths, count) else " ") else "$count", Type.count, align = TextAlign.Center)
        }
        Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().safeDrawingPadding().padding(horizontal = 10.dp, vertical = 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row(Modifier.widthIn(min = 96.dp)) { IconButton(Glyph.CLOSE, stringResource(R.string.stop), faint = true) { hush(); model.end() } }
            Say(clock(left), Type.body, color = Faint)
            Row {
                IconButton(if (choice.sound) Glyph.SOUND else Glyph.MUTE, stringResource(if (choice.sound) R.string.sound_off else R.string.sound_on), faint = true) { model.options.change { it.copy(sound = !it.sound) } }
                IconButton(if (choice.touch) Glyph.TOUCH else Glyph.STILL, stringResource(if (choice.touch) R.string.touch_off else R.string.touch_on), faint = true, enabled = pulse.present) { model.options.change { it.copy(touch = !it.touch) } }
            }
        }
    }
}
