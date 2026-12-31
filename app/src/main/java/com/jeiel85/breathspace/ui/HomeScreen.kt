package com.jeiel85.breathspace.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jeiel85.breathspace.BreathViewModel
import com.jeiel85.breathspace.Place
import com.jeiel85.breathspace.R
import com.jeiel85.breathspace.session.Beat
import com.jeiel85.breathspace.session.Breath
import com.jeiel85.breathspace.session.BreathPhase
import com.jeiel85.breathspace.session.BreathingPattern
import com.jeiel85.breathspace.session.Mood
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs

/** 눕힌 전화처럼 낮은 화면. 해파리를 가운데 두고 글은 왼쪽, 조작은 오른쪽으로 보낸다. */
@Composable
fun lowScreen() = LocalConfiguration.current.screenHeightDp < 520

val LENGTHS = listOf(60, 180, 300, 600)

fun nameOf(mood: Mood) = when (mood) {
    Mood.CALM -> R.string.when_calm; Mood.TENSE -> R.string.when_tense; Mood.TIRED -> R.string.when_tired; Mood.BUSY_MIND -> R.string.when_busy; Mood.OWN -> R.string.when_own; Mood.UNSURE -> R.string.when_unsure
}

@Composable
fun HomeScreen(model: BreathViewModel, sea: Sea) {
    val choice by model.options.choice.collectAsStateWithLifecycle(); val records by model.records.collectAsStateWithLifecycle(); val seconds by model.seconds.collectAsStateWithLifecycle()
    val pager = rememberPagerState(Mood.pages.indexOf(choice.mood).coerceAtLeast(0)) { Mood.pages.size }
    var born by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(pager) { snapshotFlow { pager.currentPage + pager.currentPageOffsetFraction }.collect { sea.page = it } }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.distinctUntilChanged().collect { i ->
            // 멈춘 자리의 해파리가 그 숨을 처음부터 보여 준다.
            val pattern = Mood.pages[i].pattern ?: BreathingPattern.LONG_EXHALE; val from = SystemClock.elapsedRealtime(); born = from
            model.choose(Mood.pages[i])
            sea.lead = { now, _ -> val s = pattern.stateAt(now - from); Beat(Breath.open(s), Breath.light(s)) }
        }
    }
    Tune(sea, records) { depth = 0f; show = 1f; veil = 0f; middle = 0f; near = false; seeds = companions(records.orEmpty(), System.currentTimeMillis()) }

    val low = lowScreen(); val density = LocalDensity.current
    // 조작하는 곳의 높이만큼 글을 위로 올린다. 큰 글자에서도 서로 덮지 않는다.
    var under by remember { mutableStateOf(0.dp) }
    HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { i -> Page(Mood.pages[i], pager, i, born, low, under) }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 10.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Say(stringResource(R.string.app_title), Type.body, Modifier.weight(1f), color = Dim)
            IconButton(Glyph.LOG, stringResource(R.string.log_open)) { model.go(Place.LOG) }
            IconButton(Glyph.SETTINGS, stringResource(R.string.settings_title)) { model.go(Place.SETTINGS) }
        }
        Spacer(Modifier.weight(1f))
        Column(Modifier.align(if (low) Alignment.End else Alignment.CenterHorizontally).onSizeChanged { under = with(density) { it.height.toDp() } }.padding(bottom = if (low) 10.dp else 22.dp, start = 12.dp, end = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Dots(pager)
            Row(Modifier.padding(top = 14.dp, bottom = 18.dp).selectableGroup(), Arrangement.spacedBy(2.dp)) {
                for (s in LENGTHS) Pick(stringResource(R.string.minutes, s / 60), s == seconds) { model.length(s) }
            }
            Pill(stringResource(R.string.start), Modifier.widthIn(min = 208.dp), strong = true) { model.start(Mood.pages[pager.currentPage]) }
            // 처음 쓰는 사람에게만 보이는 한 줄
            Say(if (records?.isEmpty() == true) stringResource(R.string.first_note) else "", Type.small, Modifier.padding(top = 14.dp).widthIn(max = 300.dp), TextAlign.Center, Faint, 3)
        }
    }
}

/** 최근 한 달의 숨이 저마다 한 마리씩 멀리 떠 있다. */
fun companions(records: List<com.jeiel85.breathspace.data.database.BreathingSessionEntity>, now: Long): List<Pair<Long, Mood>> =
    records.filter { now - it.timestamp < 30L * 24 * 3600_000 }.take(12).map { it.timestamp / 1000 to (Mood.fromStored(it.moodBefore) ?: Mood.UNSURE) }

@Composable
private fun Page(mood: Mood, pager: PagerState, index: Int, born: Long, low: Boolean, under: Dp) {
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            Modifier.align(if (low) Alignment.CenterStart else Alignment.BottomCenter).padding(bottom = if (low) 0.dp else under + 24.dp, start = 28.dp, end = 28.dp).graphicsLayer {
                val off = abs(index - pager.currentPage - pager.currentPageOffsetFraction); alpha = (1 - off * 1.8f).coerceIn(0f, 1f)
            },
            horizontalAlignment = if (low) Alignment.Start else Alignment.CenterHorizontally,
        ) {
            Say(stringResource(nameOf(mood)), Type.display, align = if (low) TextAlign.Start else TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            val pattern = mood.pattern
            if (pattern == null) Say(stringResource(R.string.own_how), Type.body, align = if (low) TextAlign.Start else TextAlign.Center, color = Dim) else Rhythm(pattern, if (pager.settledPage == index) born else null)
        }
    }
}

@Composable
fun phaseName(phase: BreathPhase) = stringResource(when (phase) { BreathPhase.INHALE -> R.string.inhale; BreathPhase.EXHALE -> R.string.exhale; else -> R.string.hold })

/** "들숨 4 머묾 2 날숨 6". 지금 해파리가 하는 것이 밝다. */
@Composable
private fun Rhythm(pattern: BreathingPattern, from: Long?) {
    var now by remember { mutableStateOf<BreathPhase?>(null) }
    LaunchedEffect(pattern, from) { if (from != null) while (true) withFrameMillis { now = pattern.stateAt(SystemClock.elapsedRealtime() - from).phase } else now = null }
    val parts = BreathPhase.entries.filter { pattern.seconds(it) > 0 }
    val said = parts.map { stringResource(R.string.part, phaseName(it), pattern.seconds(it)) }
    Row(Modifier.clearAndSetSemantics { contentDescription = said.joinToString(", ") }, Arrangement.spacedBy(16.dp)) { parts.forEachIndexed { i, p -> Say(said[i], Type.body, color = if (now == p) Ink else Faint) } }
}

@Composable
private fun Dots(pager: PagerState) = Canvas(Modifier.size(80.dp, 8.dp).clearAndSetSemantics { testTag = "dots" }) {
    val at = pager.currentPage + pager.currentPageOffsetFraction
    for (i in 0 until pager.pageCount) { val near = (1 - abs(i - at)).coerceIn(0f, 1f); drawCircle(Ink.copy(alpha = 0.30f + 0.70f * near), (2.2f + 1.1f * near).dp.toPx(), Offset(size.width * (i + 0.5f) / pager.pageCount, size.height / 2)) }
}
