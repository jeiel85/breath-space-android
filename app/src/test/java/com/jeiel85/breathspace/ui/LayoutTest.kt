package com.jeiel85.breathspace.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.jeiel85.breathspace.BreathViewModel
import com.jeiel85.breathspace.Place
import com.jeiel85.breathspace.session.Mood
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** 작은 전화, 눕힌 화면, 큰 글자에서 글이 서로 덮이지 않는지 본다. 그림은 `-Dshots=폴더`를 줄 때만 남긴다. */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34])
class LayoutTest(private val name: String, private val size: String, private val scale: Float) {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun `글과 단추가 다 보인다`() {
        RuntimeEnvironment.setQualifiers("+$size"); RuntimeEnvironment.setFontScale(scale); rule.activityRule.scenario.recreate()
        val model = BreathViewModel(ApplicationProvider.getApplicationContext<Application>(), SavedStateHandle()); val en = size.startsWith("en")
        rule.mainClock.autoAdvance = false; rule.setContent { BreathApp(model, still = true) }
        fun settle() = repeat(3) { rule.mainClock.advanceTimeBy(500); Thread.sleep(15); rule.waitForIdle() }
        fun shot(at: String) { System.getProperty("shots")?.let { rule.onRoot().captureRoboImage("$it/$name-$at.png", RoborazziOptions(taskType = RoborazziTaskType.Record)) } }
        settle(); shot("home"); rule.onNodeWithText(if (en) "Start" else "시작").assertIsDisplayed(); rule.onNodeWithText(if (en) "10 min" else "10분").assertIsDisplayed()
        val rhythm = rule.onNodeWithContentDescription(if (en) "In 4, Hold 2, Out 6" else "들숨 4, 머묾 2, 날숨 6").fetchSemanticsNode().boundsInRoot; val dots = rule.onNodeWithTag("dots").fetchSemanticsNode().boundsInRoot
        assert(!rhythm.overlaps(dots)) { "박자 $rhythm 과 점 $dots 이 겹친다" }
        val title = rule.onNodeWithText(if (en) "When you feel calm" else "편안할 때").fetchSemanticsNode().boundsInRoot; val first = rule.onNodeWithText(if (en) "1 min" else "1분").fetchSemanticsNode().boundsInRoot
        assert(!title.overlaps(first)) { "제목 $title 과 시간 $first 이 겹친다" }
        model.start(Mood.CALM); settle(); shot("breathe"); rule.onNodeWithText(if (en) "Breathe in" else "들이마셔요").assertIsDisplayed()
        ShadowSystemClock.advanceBy(Duration.ofSeconds(61)); model.end(); settle(); shot("after"); rule.onNodeWithText(if (en) "Finish" else "끝내기").performScrollTo().assertIsDisplayed()
        model.go(Place.LOG); settle(); shot("log"); model.go(Place.SETTINGS); settle(); shot("settings"); model.eraseAll(); settle()
    }

    companion object {
        @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0}") fun cases() = listOf(
            arrayOf<Any>("small", "ko-w320dp-h568dp-port-xhdpi", 1f), arrayOf<Any>("large", "ko-w360dp-h740dp-port-xhdpi", 1.5f), arrayOf<Any>("wide", "ko-w740dp-h360dp-land-xhdpi", 1f), arrayOf<Any>("english", "en-w360dp-h740dp-port-xhdpi", 1f),
        )
    }
}
