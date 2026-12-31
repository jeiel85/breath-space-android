package com.jeiel85.breathspace.ui

import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jeiel85.breathspace.BreathViewModel
import com.jeiel85.breathspace.Place
import com.jeiel85.breathspace.sea.SeaSurface
import com.jeiel85.breathspace.session.Beat
import com.jeiel85.breathspace.session.Mood

/** 화면들이 바다에 하는 말. 바다를 그릴 수 없는 기기나 시험에서는 아무 일도 하지 않는다. */
class Sea {
    var surface: SeaSurface? = null
        set(value) { field = value; value?.let { tell(it) } }
    var page = 0f; set(value) { field = value; surface?.page = value }
    var depth = 0f; set(value) { field = value; surface?.depth = value }
    var show = 1f; set(value) { field = value; surface?.show = value }
    var veil = 0f; set(value) { field = value; surface?.veil = value }
    var middle = 0f; set(value) { field = value; surface?.middle = value }
    var near = false; set(value) { field = value; surface?.near = value }
    var seeds: List<Pair<Long, Mood>> = emptyList(); set(value) { if (field != value) { field = value; surface?.seeds = value } }
    var lead: ((Long, Float) -> Beat)? = null; set(value) { field = value; if (value != null) surface?.lead = value }
    private fun tell(s: SeaSurface) { s.page = page; s.depth = depth; s.show = show; s.veil = veil; s.near = near; s.middle = middle; s.seeds = seeds; lead?.let { s.lead = it } }
}

@Composable
fun BreathApp(model: BreathViewModel, still: Boolean = false) {
    val sea = remember { Sea() }
    val place by model.place.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF17365F), Color(0xFF06122B), Color(0xFF01040C))))) {
        if (!still) SeaView(sea)
        AnimatedContent(place, transitionSpec = { fadeIn(tween(700, 250)) togetherWith fadeOut(tween(350)) }, label = "place") { at ->
            Box(Modifier.fillMaxSize()) {
                when (at) {
                    Place.SEA -> HomeScreen(model, sea)
                    Place.BREATHE -> BreatheScreen(model, sea)
                    Place.AFTER -> AfterScreen(model, sea)
                    Place.LOG -> LogScreen(model, sea)
                    Place.SETTINGS -> SettingsScreen(model, sea)
                }
            }
        }
    }
    BackHandler(place != Place.SEA) { if (place == Place.BREATHE) model.end() else model.go(Place.SEA) }
}

@Composable
private fun SeaView(sea: Sea) {
    var broken by remember { mutableStateOf(false) }
    if (broken) return
    val owner = LocalLifecycleOwner.current
    AndroidView({ SeaSurface(it) { broken = true }.apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO; sea.surface = this } }, Modifier.fillMaxSize())
    DisposableEffect(owner) {
        val watch = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) sea.surface?.onResume() else if (e == Lifecycle.Event.ON_PAUSE) sea.surface?.onPause() }
        owner.lifecycle.addObserver(watch)
        onDispose { owner.lifecycle.removeObserver(watch); sea.surface = null }
    }
}

/** 화면이 나타날 때 바다를 그 화면에 맞춘다. */
@Composable
fun Tune(sea: Sea, vararg keys: Any?, set: Sea.() -> Unit) = LaunchedEffect(*keys) { sea.set() }
