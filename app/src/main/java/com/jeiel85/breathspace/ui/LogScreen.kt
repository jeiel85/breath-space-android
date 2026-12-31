package com.jeiel85.breathspace.ui

import android.os.SystemClock
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jeiel85.breathspace.BreathViewModel
import com.jeiel85.breathspace.Place
import com.jeiel85.breathspace.R
import com.jeiel85.breathspace.data.database.BreathingSessionEntity
import com.jeiel85.breathspace.session.Beat
import com.jeiel85.breathspace.session.Light
import com.jeiel85.breathspace.session.Mood
import com.jeiel85.breathspace.session.MoodAfter
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Date

/** 이번 달에서 [back]달 앞의 처음과 끝. */
fun month(back: Int, now: Long): LongRange {
    val c = Calendar.getInstance().apply { timeInMillis = now; set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0); add(Calendar.MONTH, -back) }
    val from = c.timeInMillis; c.add(Calendar.MONTH, 1); return from until c.timeInMillis
}

fun glowOf(mood: Mood) = when (mood) { Mood.TENSE -> Color(0xFFFF9A7A); Mood.TIRED -> Color(0xFFFFCF6B); Mood.BUSY_MIND -> Color(0xFF7FE8D2); Mood.OWN -> Color(0xFFC3A2FF); else -> Color(0xFF8FC4FF) }

@Composable
fun LogScreen(model: BreathViewModel, sea: Sea) {
    val held by model.records.collectAsStateWithLifecycle(); val records = held ?: return
    val erased by model.erased.collectAsStateWithLifecycle()
    var back by rememberSaveable { mutableIntStateOf(0) }
    val now = remember(records) { System.currentTimeMillis() }
    val range = remember(back, now) { month(back, now) }
    val shown = remember(records, range) { records.filter { it.timestamp in range } }
    val oldest = records.lastOrNull()?.timestamp ?: now
    val list = rememberLazyListState()
    Tune(sea, shown) { depth = 0.35f; show = 0f; middle = 0f; near = true; seeds = shown.take(24).map { it.timestamp / 1000 to (Mood.fromStored(it.moodBefore) ?: Mood.UNSURE) }; lead = { t, _ -> Beat(0.5f + 0.5f * kotlin.math.sin(t % 60000 / 1000f * 0.7f), Light(2.1f, 0f)) } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val open = maxHeight * 0.60f; val px = with(LocalDensity.current) { open.toPx() }
        LaunchedEffect(list) { snapshotFlow { if (list.firstVisibleItemIndex > 0) 1f else (list.firstVisibleItemScrollOffset / px * 1.4f).coerceIn(0f, 1f) }.collect { sea.veil = it } }
        // 위로 올린 줄은 머리글에 닿기 전에 물속으로 사라진다.
        val top = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
        LazyColumn(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
            drawContent(); val from = (top + 70.dp).toPx(); drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), from, from + 56.dp.toPx()), blendMode = BlendMode.DstIn)
        }, list, horizontalAlignment = Alignment.CenterHorizontally) {
            item { Spacer(Modifier.height(open)) }
            if (shown.isEmpty()) item { Say(stringResource(if (records.isEmpty()) R.string.log_empty else R.string.log_empty_month), Type.body, Modifier.padding(24.dp), TextAlign.Center, Dim) }
            items(shown, { it.id }) { Entry(it, Modifier.animateItem()) { model.erase(it) } }
            item { Spacer(Modifier.navigationBarsPadding().height(96.dp)) }
        }
        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0x99010612), Color.Transparent))).safeDrawingPadding().padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                IconButton(Glyph.CLOSE, stringResource(R.string.close)) { model.go(Place.SEA) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(Glyph.BACK, stringResource(R.string.month_before), enabled = oldest < range.first) { back++ }
                    Say(monthName(range.first), Type.title, Modifier.widthIn(min = 96.dp), TextAlign.Center)
                    IconButton(Glyph.NEXT, stringResource(R.string.month_after), enabled = back > 0) { back-- }
                }
                Spacer(Modifier.size(48.dp))
            }
            if (shown.isNotEmpty()) Say(stringResource(R.string.log_sum, shown.size, span(shown.sumOf { it.durationSeconds })), Type.body, color = Dim)
        }
        AnimatedVisibility(erased != null, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp), enter = fadeIn(), exit = fadeOut()) {
            LaunchedEffect(erased) { delay(6000); model.erased.value = null }
            Row(Modifier.clip(CircleShape).background(Color(0xE60B1B38)).padding(start = 22.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Say(stringResource(R.string.erased), Type.body); Pick(stringResource(R.string.undo), true, Modifier.padding(start = 14.dp, top = 5.dp, bottom = 5.dp)) { model.restore() }
            }
        }
    }
}

@Composable
private fun monthName(at: Long): String {
    val locale = LocalConfiguration.current.locales[0]; val year = Calendar.getInstance().get(Calendar.YEAR) == Calendar.getInstance().apply { timeInMillis = at }.get(Calendar.YEAR)
    return DateFormat.format(DateFormat.getBestDateTimePattern(locale, if (year) "LLLL" else "yLLLL"), Date(at)).toString()
}

@Composable
private fun Entry(r: BreathingSessionEntity, modifier: Modifier, onErase: () -> Unit) {
    val mood = Mood.fromStored(r.moodBefore) ?: Mood.UNSURE; val after = MoodAfter.fromStored(r.moodAfter)?.takeIf { it != MoodAfter.UNSURE }
    val context = LocalContext.current; val locale = LocalConfiguration.current.locales[0]; val at = Date(r.timestamp)
    val day = DateFormat.format(DateFormat.getBestDateTimePattern(locale, "MMMdEEE"), at).toString(); val time = DateFormat.getTimeFormat(context).format(at)
    Row(modifier.widthIn(max = 560.dp).fillMaxWidth().padding(start = 24.dp, end = 10.dp, top = 9.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(26.dp)) { val c = glowOf(mood); drawCircle(Brush.radialGradient(listOf(c, c.copy(alpha = 0.35f), Color.Transparent))); drawCircle(Color.White.copy(alpha = 0.85f), 2.6.dp.toPx()) }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Say("$day  $time", Type.body)
            Say(listOfNotNull(span(r.durationSeconds), stringResource(nameOf(mood)), after?.let { stringResource(R.string.after_then, stringResource(nameOf(it))) }).joinToString("  "), Type.small)
        }
        IconButton(Glyph.CLOSE, stringResource(R.string.erase_one, "$day $time"), faint = true, onClick = onErase)
    }
}
