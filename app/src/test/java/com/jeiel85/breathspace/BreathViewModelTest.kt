package com.jeiel85.breathspace

import android.app.Application
import android.os.Looper
import android.os.SystemClock
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jeiel85.breathspace.session.Mood
import com.jeiel85.breathspace.session.MoodAfter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BreathViewModelTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val made = mutableListOf<BreathViewModel>()
    private fun model(handle: SavedStateHandle = SavedStateHandle()) = BreathViewModel(app, handle).also { made += it; until { it.records.value != null } }
    private fun pass(seconds: Long) = ShadowSystemClock.advanceBy(Duration.ofSeconds(seconds))

    /** 저장소는 다른 줄기에서 일하므로 결과가 화면에 닿을 때까지 기다린다. */
    private fun until(what: () -> Boolean) {
        val end = System.nanoTime() + 5_000_000_000L
        while (!what()) { shadowOf(Looper.getMainLooper()).idle(); if (System.nanoTime() > end) error("기다려도 오지 않음"); Thread.sleep(5) }
    }

    @After fun close() { made.last().eraseAll(); until { made.last().records.value!!.isEmpty() } }

    @Test fun `끝까지 하면 기록이 남고 고른 기분이 거기에 붙는다`() {
        val m = model(); m.start(Mood.CALM); assertEquals(Place.BREATHE, m.place.value); pass(61); m.end()
        assertEquals(Place.AFTER, m.place.value); assertEquals(5, m.done.value!!.breaths); assertEquals(60, m.done.value!!.seconds)
        until { m.records.value!!.size == 1 && m.done.value!!.id > 0 }; assertEquals("unsure", m.records.value!![0].moodAfter); assertEquals("calm", m.records.value!![0].moodBefore)
        m.feel(MoodAfter.LIGHTER); until { m.records.value!![0].moodAfter == "lighter" }
        m.feel(MoodAfter.LIGHTER); until { m.records.value!![0].moodAfter == "unsure" }; assertEquals("한 번 숨 쉰 것은 한 줄", 1, m.records.value!!.size)
    }

    @Test fun `저장되기 전에 고른 기분도 잃지 않는다`() {
        val m = model(); m.start(Mood.TIRED); pass(61); m.end(); m.feel(MoodAfter.CALM); until { m.records.value!!.firstOrNull()?.moodAfter == "calm" }
    }

    @Test fun `도중에 그만두면 실제로 한 만큼 남고 너무 짧으면 남지 않는다`() {
        val m = model(); m.start(Mood.CALM); pass(12); m.end(); assertEquals(Place.SEA, m.place.value); assertNull(m.done.value)
        m.start(Mood.CALM); pass(41); m.end(); until { m.records.value!!.isNotEmpty() }; assertEquals(listOf(41), m.records.value!!.map { it.durationSeconds })
    }

    @Test fun `앱이 밀려났다 돌아오면 하던 숨을 멈춘 채로 보인다`() {
        val handle = SavedStateHandle(); val m = model(handle); m.start(Mood.BUSY_MIND); pass(20); m.pause()
        val again = model(handle); val s = again.session!!
        assertEquals(Place.BREATHE, again.place.value); assertEquals(Mood.BUSY_MIND, s.mood); assertFalse(s.running); assertEquals(20_000, s.elapsed(SystemClock.elapsedRealtime())); assertEquals(64_000, s.total)
        again.resume(); pass(44); assertTrue(s.done(SystemClock.elapsedRealtime()))
        again.end(); assertEquals("끝난 숨은 다시 나타나지 않는다", Place.SEA, model(handle).place.value)
    }

    @Test fun `고른 시간은 다음에도 그대로다`() {
        val m = model(); m.length(180); until { m.seconds.value == 180 }; m.start(Mood.CALM); assertEquals(180_000, m.session!!.total); until { model().seconds.value == 180 }
        m.length(60); until { m.seconds.value == 60 }
    }

    @Test fun `지운 기록을 되돌린다`() {
        val m = model(); m.start(Mood.TENSE); pass(61); m.end(); until { m.records.value!!.size == 1 }; val r = m.records.value!![0]
        m.erase(r); until { m.records.value!!.isEmpty() }; m.restore(); until { m.records.value!!.size == 1 }; assertEquals(r, m.records.value!![0]); assertNull(m.erased.value)
    }
}
