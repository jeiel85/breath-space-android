package com.jeiel85.breathspace.ui.screens

import android.os.SystemClock
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.breathspace.R
import com.jeiel85.breathspace.session.BreathPhase
import com.jeiel85.breathspace.session.BreathingPattern
import com.jeiel85.breathspace.session.BreathingTimeline
import com.jeiel85.breathspace.ui.components.BreathingOrb
import com.jeiel85.breathspace.ui.components.BreathingPhaseText
import com.jeiel85.breathspace.ui.components.CalmButton
import com.jeiel85.breathspace.ui.components.SoftGradientBackground
import com.jeiel85.breathspace.ui.components.nameRes
import com.jeiel85.breathspace.ui.components.patternDetail
import com.jeiel85.breathspace.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun BreathingSessionScreen(
    sessionDurationSeconds: Int,
    pattern: BreathingPattern,
    onSessionCompleted: () -> Unit,
    onBackToHome: () -> Unit
) {
    val totalMillis = sessionDurationSeconds * 1000L
    // Saveable so a configuration change (rotation, dark mode, locale) does not restart the session.
    var isPaused by rememberSaveable { mutableStateOf(false) }
    var elapsedMillis by rememberSaveable { mutableLongStateOf(0L) }
    val remainingMillis = (totalMillis - elapsedMillis).coerceAtLeast(0L)

    // Following the orb means not touching the phone, so the display would time out mid-session.
    // Keep it on while the session runs and let it sleep again when paused or left.
    val view = LocalView.current
    DisposableEffect(view, isPaused) {
        view.keepScreenOn = !isPaused
        onDispose { view.keepScreenOn = false }
    }

    // Smooth ticker update, measured against the monotonic clock so slow frames do not stretch the session
    LaunchedEffect(key1 = isPaused) {
        if (!isPaused) {
            val bankedMillis = elapsedMillis
            val segmentStart = SystemClock.elapsedRealtime()
            while (elapsedMillis < totalMillis) {
                delay(16L)
                elapsedMillis = BreathingTimeline.elapsedMillis(
                    bankedMillis = bankedMillis,
                    segmentStartMillis = segmentStart,
                    nowMillis = SystemClock.elapsedRealtime(),
                    totalMillis = totalMillis
                )
            }
            onSessionCompleted()
        }
    }

    // Where the session is inside the breathing pattern chosen for the mood
    val phaseState = pattern.stateAt(elapsedMillis)
    val phase = phaseState.phase
    val targetScale = BreathingPattern.orbScale(phaseState)
    val phaseText = when (phase) {
        BreathPhase.INHALE -> BreathStrings.PHASE_INHALE
        BreathPhase.HOLD_FULL, BreathPhase.HOLD_EMPTY -> BreathStrings.PHASE_HOLD
        BreathPhase.EXHALE -> BreathStrings.PHASE_EXHALE
    }
    val phaseColor = when (phase) {
        BreathPhase.INHALE -> SoftMint
        BreathPhase.HOLD_FULL, BreathPhase.HOLD_EMPTY -> SoftPurple
        BreathPhase.EXHALE -> WarmPink
    }

    // Cinematic scaling dampener
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessVeryLow),
        label = "orbital_scale"
    )

    // Gentle pulse glow
    val animatedGlow by animateFloatAsState(
        targetValue = if (phase == BreathPhase.HOLD_FULL) 1.0f else 0.75f,
        animationSpec = tween(durationMillis = 1000, easing = LinearEasing),
        label = "orbital_glow"
    )

    SoftGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Simple quiet top bar with direct escape button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Which breathing pattern is running
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp)
                        .testTag("session_pattern_label")
                ) {
                    Text(
                        text = stringResource(pattern.nameRes()),
                        color = WarmIvory,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = patternDetail(pattern),
                        color = MutedSlate,
                        fontSize = 12.sp
                    )
                }
                IconButton(
                    onClick = onBackToHome,
                    modifier = Modifier.testTag("session_exit_icon")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.cd_stop_session),
                        tint = MutedSlate
                    )
                }
            }

            // Quiet unobtrusive Timer count
            val remainingSeconds = (remainingMillis + 999) / 1000
            val minutesLeft = remainingSeconds / 60
            val secondsLeft = remainingSeconds % 60
            val timeString = String.format("%d:%02d", minutesLeft, secondsLeft)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = timeString,
                    color = MutedSlate.copy(alpha = 0.5f),
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraLight,
                        fontSize = 32.sp
                    ),
                    modifier = Modifier.padding(bottom = 32.dp)
                )

                // High fidelity animated Breathing Orb
                BreathingOrb(
                    scale = animatedScale,
                    glowIntensity = animatedGlow,
                    phaseColor = phaseColor,
                    modifier = Modifier.testTag("breathing_orb")
                )

                Spacer(modifier = Modifier.height(32.dp))

                // Active instructions with beautiful transitional colors
                BreathingPhaseText(
                    phaseText = phaseText,
                    comfortText = if (phase == BreathPhase.EXHALE) stringResource(R.string.phase_comfort_exhale) else BreathStrings.PHASE_COMFORT,
                    phaseColor = phaseColor
                )
            }

            // Quiet interactive control buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 24.dp, start = 24.dp, end = 24.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CalmButton(
                    text = if (isPaused) stringResource(R.string.button_resume) else stringResource(R.string.button_pause),
                    onClick = { isPaused = !isPaused },
                    containerColor = if (isPaused) SoftPurple else CardMidnight,
                    contentColor = if (isPaused) DeepMidnight else WarmIvory,
                    modifier = Modifier.testTag("session_pause_resume_btn")
                )
                
                Spacer(modifier = Modifier.width(16.dp))

                CalmButton(
                    text = stringResource(R.string.button_exit),
                    onClick = onBackToHome,
                    containerColor = Color.Transparent,
                    contentColor = MutedSlate,
                    modifier = Modifier.testTag("session_exit_btn")
                )
            }
        }
    }
}
