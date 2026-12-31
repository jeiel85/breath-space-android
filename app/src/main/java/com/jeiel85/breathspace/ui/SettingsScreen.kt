package com.jeiel85.breathspace.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jeiel85.breathspace.BreathViewModel
import com.jeiel85.breathspace.BuildConfig
import com.jeiel85.breathspace.Place
import com.jeiel85.breathspace.R
import com.jeiel85.breathspace.data.Options
import java.util.Calendar

private const val PRIVACY = "https://jeiel85.github.io/breath-space-android/privacy.html"

fun hour(context: Context, minuteOfDay: Int): String = DateFormat.getTimeFormat(context).format(Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, minuteOfDay / 60); set(Calendar.MINUTE, minuteOfDay % 60) }.time)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(model: BreathViewModel, sea: Sea) {
    val context = LocalContext.current; val choice by model.options.choice.collectAsStateWithLifecycle(); val records by model.records.collectAsStateWithLifecycle()
    var allowed by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    var ask by remember { mutableStateOf(false) }; var license by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = NotificationManagerCompat.from(context).areNotificationsEnabled() }
    val permit = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> allowed = ok; model.remind(ok) }
    Tune(sea) { depth = 0.2f; veil = 1f; show = 1f; middle = 0f; near = false }

    fun remind(on: Boolean) { if (on && !allowed && Build.VERSION.SDK_INT >= 33) permit.launch(Manifest.permission.POST_NOTIFICATIONS) else model.remind(on) }
    fun pick(old: Int?) = TimePickerDialog(context, android.R.style.Theme_DeviceDefault_Dialog_Alert, { _, h, m -> model.remind(true, choice.times - setOfNotNull(old) + (h * 60 + m)) }, (old ?: 12 * 60) / 60, (old ?: 0) % 60, DateFormat.is24HourFormat(context)).show()

    Box(Modifier.fillMaxSize().safeDrawingPadding(), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 10.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Say(stringResource(R.string.settings_title), Type.title, Modifier.weight(1f).semantics { heading() }); IconButton(Glyph.CLOSE, stringResource(R.string.close)) { model.go(Place.SEA) }
            }
            Head(stringResource(R.string.section_guide))
            Toggle(stringResource(R.string.set_sound), stringResource(R.string.set_sound_note), choice.sound) { on -> model.options.change { it.copy(sound = on) } }
            Toggle(stringResource(R.string.set_touch), stringResource(R.string.set_touch_note), choice.touch) { on -> model.options.change { it.copy(touch = on) } }
            Head(stringResource(R.string.section_remind))
            Toggle(stringResource(R.string.set_remind), stringResource(R.string.set_remind_note), choice.remind) { remind(it) }
            AnimatedVisibility(choice.remind) {
                Column {
                    if (!allowed) Item(stringResource(R.string.remind_blocked), stringResource(R.string.remind_blocked_go)) { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }
                    for (t in choice.times) Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        val name = hour(context, t)
                        Box(Modifier.weight(1f).heightIn(min = 52.dp).clickable(role = Role.Button, onClickLabel = stringResource(R.string.change)) { pick(t) }, Alignment.CenterStart) { Say(name, Type.title) }
                        if (choice.times.size > 1) IconButton(Glyph.CLOSE, stringResource(R.string.erase_one, name), faint = true) { model.remind(true, choice.times - t) }
                    }
                    FlowRow(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), Arrangement.spacedBy(10.dp), Arrangement.spacedBy(8.dp)) {
                        if (choice.times.size < Options.MOST) Pill(stringResource(R.string.add_time)) { pick(null) }
                        if (allowed) Pill(stringResource(R.string.try_remind)) { model.tryReminder() }
                    }
                }
            }
            Head(stringResource(R.string.section_know))
            Say(stringResource(R.string.know_body), Type.small, Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
            Say(stringResource(R.string.know_data), Type.small, Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            if (!records.isNullOrEmpty()) Item(stringResource(R.string.erase_all)) { ask = true }
            Item(stringResource(R.string.privacy)) { try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY))) } catch (e: ActivityNotFoundException) { Toast.makeText(context, PRIVACY, Toast.LENGTH_LONG).show() } }
            Item(stringResource(R.string.font_license)) { license = true }
            Say(stringResource(R.string.version, BuildConfig.VERSION_NAME), Type.small, Modifier.padding(horizontal = 24.dp, vertical = 14.dp), color = Faint)
        }
    }
    if (ask) Sheet({ ask = false }) {
        Say(stringResource(R.string.erase_all_ask), Type.title); Spacer(Modifier.height(8.dp)); Say(stringResource(R.string.erase_all_note, records.orEmpty().size), Type.body, color = Dim); Spacer(Modifier.height(20.dp))
        Row(Modifier.align(Alignment.End), Arrangement.spacedBy(10.dp)) { Pill(stringResource(R.string.keep)) { ask = false }; Pill(stringResource(R.string.erase)) { ask = false; model.eraseAll() } }
    }
    if (license) Sheet({ license = false }) {
        val text = remember { context.assets.open("licenses/pretendard.txt").bufferedReader().use { it.readText() } }
        Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) { Say(text, Type.small) }
    }
}

@Composable
private fun Sheet(onClose: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) = Dialog(onClose) {
    Column(Modifier.widthIn(max = 460.dp).fillMaxWidth().background(androidx.compose.ui.graphics.Color(0xF20B1B38), androidx.compose.foundation.shape.RoundedCornerShape(28.dp)).padding(24.dp), content = content)
}

@Composable private fun Head(text: String) = Say(text, Type.small, Modifier.padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 4.dp).semantics { heading() }, color = Faint)

@Composable
private fun Toggle(title: String, note: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 18.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f).padding(end = 12.dp)) { Say(title, Type.body); Say(note, Type.small) }; Switch(on, title, onChange)
}

@Composable
private fun Item(title: String, note: String? = null, onClick: () -> Unit) = Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 24.dp, vertical = 10.dp), Arrangement.Center) { Say(title, Type.body); if (note != null) Say(note, Type.small) }
