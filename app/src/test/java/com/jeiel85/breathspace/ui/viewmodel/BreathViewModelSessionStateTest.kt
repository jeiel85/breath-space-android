package com.jeiel85.breathspace.ui.viewmodel

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BreathViewModelSessionStateTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun sessionLengthAndMoodSurviveProcessRecreation() {
        val handle = SavedStateHandle()
        BreathViewModel(app, handle).apply {
            sessionDurationSeconds = 180
            sessionMoodBefore = "불안해요"
        }

        // Process death: only the saved state survives into a brand-new ViewModel.
        val restoredHandle = SavedStateHandle(handle.keys().associateWith { handle.get<Any>(it) })
        val restored = BreathViewModel(app, restoredHandle)

        assertEquals(180, restored.sessionDurationSeconds)
        assertEquals("불안해요", restored.sessionMoodBefore)
    }

    @Test
    fun freshViewModelUsesDefaults() {
        val vm = BreathViewModel(app, SavedStateHandle())
        assertEquals(60, vm.sessionDurationSeconds)
        assertEquals("모르겠어요", vm.sessionMoodBefore)
    }
}
