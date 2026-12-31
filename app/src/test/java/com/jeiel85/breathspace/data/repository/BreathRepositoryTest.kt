package com.jeiel85.breathspace.data.repository

import com.jeiel85.breathspace.data.database.BreathingSessionDao
import com.jeiel85.breathspace.data.database.BreathingSessionEntity
import com.jeiel85.breathspace.data.database.UserPreferencesDao
import com.jeiel85.breathspace.data.database.UserPreferencesEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BreathRepositoryTest {
    /** Suspends inside every read and write, like a real database call, so concurrent updates can interleave. */
    private class FakePreferencesDao : UserPreferencesDao {
        val row = MutableStateFlow<UserPreferencesEntity?>(null)

        override fun getUserPreferencesFlow(): Flow<UserPreferencesEntity?> = row

        override suspend fun getUserPreferences(): UserPreferencesEntity? {
            val snapshot = row.value
            delay(10)
            return snapshot
        }

        override suspend fun saveUserPreferences(preferences: UserPreferencesEntity) {
            delay(10)
            row.value = preferences
        }
    }

    private class FakeSessionDao : BreathingSessionDao {
        val rows = MutableStateFlow<List<BreathingSessionEntity>>(emptyList())
        private var nextId = 1L

        override suspend fun insertSession(session: BreathingSessionEntity): Long {
            rows.value = listOf(session.copy(id = nextId)) + rows.value
            return nextId++
        }

        override suspend fun setMoodAfter(id: Long, mood: String) {
            rows.value = rows.value.map { if (it.id == id) it.copy(moodAfter = mood) else it }
        }

        override fun getAllSessionsFlow(): Flow<List<BreathingSessionEntity>> = rows

        override fun getSessionsSinceFlow(sinceTimestamp: Long): Flow<List<BreathingSessionEntity>> =
            rows.map { list -> list.filter { it.timestamp >= sinceTimestamp } }

        override fun getTotalSessionsCountFlow(): Flow<Int> = rows.map { it.size }

        override fun getTotalDurationFlow(): Flow<Int?> =
            rows.map { list -> if (list.isEmpty()) null else list.sumOf { it.durationSeconds } }

        override suspend fun deleteSession(id: Long) {
            rows.value = rows.value.filterNot { it.id == id }
        }

        override suspend fun deleteAllSessions() {
            rows.value = emptyList()
        }
    }

    @Test
    fun concurrentPreferenceUpdatesDoNotOverwriteEachOther() = runTest {
        val dao = FakePreferencesDao()
        val repository = BreathRepository(dao, FakeSessionDao())

        // What finishing onboarding does: two updates started back to back in separate coroutines.
        launch { repository.setOnboardingCompleted(true) }
        launch { repository.setNotificationSettings(enabled = true, hour = 7, minute = 30, frequency = 2) }
        launch { repository.setDefaultSessionDuration(180) }
        testScheduler.advanceUntilIdle()

        val saved = dao.row.value!!
        assertTrue(saved.isOnboardingCompleted)
        assertTrue(saved.isNotificationEnabled)
        assertEquals(7, saved.notificationHour)
        assertEquals(30, saved.notificationMinute)
        assertEquals(2, saved.notificationFrequency)
        assertEquals(180, saved.defaultSessionDuration)
    }

    @Test
    fun deletingOneSessionKeepsTheOthersAndClearingRemovesAll() = runTest {
        val repository = BreathRepository(FakePreferencesDao(), FakeSessionDao())
        repository.insertSession(BreathingSessionEntity(moodBefore = "tense", moodAfter = "calm", durationSeconds = 60))
        repository.insertSession(BreathingSessionEntity(moodBefore = "tired", moodAfter = "same", durationSeconds = 180))

        val first = repository.allSessionsFlow.first()
        assertEquals(2, first.size)
        assertEquals(240, repository.totalBreathingDurationFlow.first())

        repository.deleteSession(first[0].id)
        val afterDelete = repository.allSessionsFlow.first()
        assertEquals(listOf(first[1]), afterDelete)

        repository.deleteAllSessions()
        assertTrue(repository.allSessionsFlow.first().isEmpty())
        assertEquals(0, repository.totalBreathingDurationFlow.first())
        assertEquals(0, repository.totalCompletedSessionsCountFlow.first())
    }
}
