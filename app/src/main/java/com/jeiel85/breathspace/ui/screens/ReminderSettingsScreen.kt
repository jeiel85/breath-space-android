package com.jeiel85.breathspace.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jeiel85.breathspace.R
import com.jeiel85.breathspace.ui.components.CalmButton
import com.jeiel85.breathspace.ui.components.GlassCard
import com.jeiel85.breathspace.ui.components.SoftGradientBackground
import com.jeiel85.breathspace.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderSettingsScreen(
    currentEnabled: Boolean,
    currentHour: Int,
    currentMinute: Int,
    currentFrequency: Int,
    onSaveSettings: (Boolean, Int, Int, Int) -> Unit,
    onSendTestNotification: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    // Saveable so a rotation or other configuration change does not throw away unsaved edits.
    var enabled by rememberSaveable { mutableStateOf(currentEnabled) }
    var hour by rememberSaveable { mutableIntStateOf(currentHour) }
    var minute by rememberSaveable { mutableIntStateOf(currentMinute) }
    var frequency by rememberSaveable { mutableIntStateOf(currentFrequency) }

    // The back arrow and the system back button both leave the screen the same way: edits are kept.
    // Nothing is written (and no alarm is re-armed) when nothing was changed.
    val saveAndLeave: () -> Unit = {
        if (enabled != currentEnabled || hour != currentHour || minute != currentMinute || frequency != currentFrequency) {
            onSaveSettings(enabled, hour, minute, frequency)
        }
        onBack()
    }
    BackHandler(onBack = saveAndLeave)

    // Re-checked every time the screen comes back to the front, so a permission taken away in system
    // settings shows up here instead of leaving the switch on with no reminders arriving.
    var permissionGranted by remember { mutableStateOf(hasNotificationPermission(context)) }
    LifecycleResumeEffect(Unit) {
        permissionGranted = hasNotificationPermission(context)
        onPauseOrDispose { }
    }

    // Android 13+ drops notifications silently without POST_NOTIFICATIONS, so enabling reminders or sending a
    // test without it would look like it worked while nothing is ever shown. Ask first and say so when denied.
    var testAfterPermission by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        if (granted) {
            if (testAfterPermission) {
                onSendTestNotification()
                Toast.makeText(context, context.getString(R.string.test_notif_sent), Toast.LENGTH_SHORT).show()
            } else {
                enabled = true
            }
        } else {
            Toast.makeText(context, context.getString(R.string.notif_permission_denied), Toast.LENGTH_LONG).show()
        }
        testAfterPermission = false
    }

    SoftGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Header Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = saveAndLeave,
                    modifier = Modifier.testTag("reminder_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = WarmIvory
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = BreathStrings.NOTIF_SETTINGS_TITLE,
                    color = WarmIvory,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                // Toggle Enable Card
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        ) {
                            Text(
                                text = BreathStrings.NOTIF_ENABLE,
                                color = WarmIvory,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.notif_enable_desc),
                                color = MutedSlate,
                                fontSize = 12.sp
                            )
                        }

                        Switch(
                            checked = enabled,
                            onCheckedChange = { checked ->
                                if (checked && !hasNotificationPermission(context)) {
                                    testAfterPermission = false
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    enabled = checked
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = DeepMidnight,
                                checkedTrackColor = SoftPurple,
                                uncheckedThumbColor = MutedSlate,
                                uncheckedTrackColor = BorderMidnight
                            ),
                            modifier = Modifier.testTag("reminder_enable_switch")
                        )
                    }
                }

                if (enabled && !permissionGranted) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.notif_permission_denied),
                        color = WarmPink,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reminder_permission_notice")
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Custom tactile Time Selector (Slide/Increment dials) when enabled
                AnimatedVisibility(
                    visible = enabled,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = BreathStrings.NOTIF_TIME_SELECT,
                                color = SoftPurple,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 16.dp)
                            )

                            // Time written the way the device's language and 12/24-hour setting write it
                            val timeFormattedString = remember(hour, minute) {
                                val time = java.util.Calendar.getInstance().apply {
                                    set(java.util.Calendar.HOUR_OF_DAY, hour)
                                    set(java.util.Calendar.MINUTE, minute)
                                }.time
                                android.text.format.DateFormat.getTimeFormat(context).format(time)
                            }
                            Text(
                                text = timeFormattedString,
                                color = WarmIvory,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.ExtraLight,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            // Tactile steppers for Hour and Minute
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Hour Setter
                                Column(modifier = Modifier.weight(1f)) {
                                    val hrLabel = stringResource(R.string.notif_hour_label)
                                    val hourDown = stringResource(R.string.cd_hour_decrease)
                                    val hourUp = stringResource(R.string.cd_hour_increase)
                                    Text(hrLabel, color = MutedSlate, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(CardMidnight)
                                            .border(1.dp, BorderMidnight, RoundedCornerShape(12.dp))
                                            .padding(4.dp)
                                    ) {
                                        IconButton(
                                            onClick = { hour = if (hour > 0) hour - 1 else 23 },
                                            modifier = Modifier.semantics { contentDescription = hourDown }
                                        ) {
                                            Text("-", color = SoftPurple, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text(text = String.format("%02d", hour), color = WarmIvory, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                        IconButton(
                                            onClick = { hour = (hour + 1) % 24 },
                                            modifier = Modifier.semantics { contentDescription = hourUp }
                                        ) {
                                            Text("+", color = SoftPurple, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                // Minute Setter
                                Column(modifier = Modifier.weight(1f)) {
                                    val minLabel = stringResource(R.string.notif_minute_label)
                                    val minuteDown = stringResource(R.string.cd_minute_decrease)
                                    val minuteUp = stringResource(R.string.cd_minute_increase)
                                    Text(minLabel, color = MutedSlate, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(CardMidnight)
                                            .border(1.dp, BorderMidnight, RoundedCornerShape(12.dp))
                                            .padding(4.dp)
                                    ) {
                                        IconButton(
                                            onClick = { minute = if (minute >= 5) minute - 5 else 55 },
                                            modifier = Modifier.semantics { contentDescription = minuteDown }
                                        ) {
                                            Text("-", color = SoftPurple, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text(text = String.format("%02d", minute), color = WarmIvory, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                        IconButton(
                                            onClick = { minute = (minute + 5) % 60 },
                                            modifier = Modifier.semantics { contentDescription = minuteUp }
                                        ) {
                                            Text("+", color = SoftPurple, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Daily Frequency Select
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = BreathStrings.NOTIF_FREQUENCY_SELECT,
                                color = SoftPurple,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 16.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val options = listOf(
                                    1 to stringResource(R.string.notif_freq_short_1),
                                    2 to stringResource(R.string.notif_freq_short_2),
                                    3 to stringResource(R.string.notif_freq_short_3)
                                )

                                options.forEach { (freq, label) ->
                                    val isSel = frequency == freq
                                    val bgColor by animateColorAsState(
                                        targetValue = if (isSel) SoftPurple.copy(alpha = 0.15f) else CardMidnight,
                                        label = "bg"
                                    )
                                    val borderColor by animateColorAsState(
                                        targetValue = if (isSel) SoftPurple else BorderMidnight,
                                        label = "border"
                                    )

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(bgColor)
                                            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                                            .clickable { frequency = freq }
                                            .testTag("freq_$freq"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (isSel) SoftPurple else WarmIvory,
                                            fontSize = 14.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Test Alert card
                CalmButton(
                    text = BreathStrings.BUTTON_NOTIF_TEST,
                    onClick = {
                        if (hasNotificationPermission(context)) {
                            onSendTestNotification()
                            Toast.makeText(context, context.getString(R.string.test_notif_sent), Toast.LENGTH_SHORT).show()
                        } else {
                            testAfterPermission = true
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    containerColor = CardMidnight,
                    contentColor = SoftPurple,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, BorderMidnight, RoundedCornerShape(18.dp))
                        .testTag("reminder_test_btn")
                )

                Spacer(modifier = Modifier.height(24.dp))
            }

            // Bottom CTA to save, kept outside the scrolling area so it is always reachable
            CalmButton(
                text = stringResource(R.string.button_save_settings),
                onClick = {
                    onSaveSettings(enabled, hour, minute, frequency)
                    val savedMessage = if (enabled) R.string.settings_saved_enabled else R.string.settings_saved_disabled
                    Toast.makeText(context, context.getString(savedMessage), Toast.LENGTH_SHORT).show()
                    onBack()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp)
                    .testTag("reminder_save_btn")
            )
        }
    }
}

private fun hasNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
