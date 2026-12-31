package com.jeiel85.breathspace.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jeiel85.breathspace.BreathViewModel
import com.jeiel85.breathspace.Place
import com.jeiel85.breathspace.session.Mood
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.io.File
import java.time.Duration

/** 바다를 그리지 않고 글과 단추만 본다. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "ko-w360dp-h640dp-xhdpi")
class ScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private lateinit var model: BreathViewModel

    @Before fun open() {
        model = BreathViewModel(ApplicationProvider.getApplicationContext(), SavedStateHandle())
        rule.mainClock.autoAdvance = false; rule.setContent { BreathApp(model, still = true) }; settle()
    }
    private fun settle(ms: Long = 1500) { repeat(3) { rule.mainClock.advanceTimeBy(ms / 3); Thread.sleep(15); rule.waitForIdle() } }

    @Test fun `작은 화면에서도 고르고 시작할 수 있다`() {
        rule.onNodeWithText("편안할 때").assertIsDisplayed(); rule.onNodeWithText("1분").assertIsSelected(); rule.onNodeWithText("시작").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        rule.onNodeWithText("어지러우면 멈추고 평소처럼 숨 쉬세요.").assertIsDisplayed()
        rule.onNodeWithText("시작").performClick(); settle(); assertEquals(Place.BREATHE, model.place.value); rule.onNodeWithText("들이마셔요").assertIsDisplayed()
    }

    @Test fun `끝나면 기분을 묻고 돌아간다`() {
        model.start(Mood.CALM); ShadowSystemClock.advanceBy(Duration.ofSeconds(61)); model.end(); settle()
        rule.onNodeWithText("5번 숨 쉬었어요").assertIsDisplayed(); rule.onNodeWithText("가뿐해요").performClick(); settle(); rule.onNodeWithText("가뿐해요").assertIsSelected()
        rule.onNodeWithText("끝내기").performClick(); settle(); assertEquals(Place.SEA, model.place.value); model.eraseAll(); settle()
    }

    @Test fun `기록이 없으면 무엇이 쌓이는지 알려 준다`() {
        rule.onNodeWithContentDescription("기록").performClick(); settle(); rule.onNodeWithText("숨을 한 번 쉴 때마다 여기에 한 마리씩 늘어요.").assertExists(); rule.onNodeWithContentDescription("닫기").performClick(); settle(); assertEquals(Place.SEA, model.place.value)
    }

    @Test fun `알림은 처음에 꺼져 있고 의료 안내가 있다`() {
        rule.onNodeWithContentDescription("설정").performClick(); settle(); rule.onNodeWithContentDescription("숨 쉴 때 알려 주기").assertIsOff(); rule.onNodeWithContentDescription("물소리").assertIsOff()
        rule.onNodeWithText("병을 진단하거나 치료하지 않아요", substring = true).performScrollTo().assertIsDisplayed()
    }
}

class WordsTest {
    private fun words(path: String) = Regex("<string name=\"(\\w+)\">(.*?)</string>").findAll(File("src/main/res/$path/strings.xml").readText()).associate { it.groupValues[1] to it.groupValues[2] }

    @Test fun `두 말이 같은 이름과 같은 빈칸을 갖는다`() {
        val en = words("values"); val ko = words("values-ko"); assertEquals(en.keys, ko.keys); val hole = Regex("%\\d\\$[.\\d]*[sdf]")
        for ((k, v) in en) assertEquals(k, hole.findAll(v).map { it.value }.sorted().toList(), hole.findAll(ko.getValue(k)).map { it.value }.sorted().toList())
        assertTrue("영어 글에 한글이 섞이지 않는다", en.values.none { it.any { c -> c in '가'..'힣' } })
    }
}
