package com.jeiel85.breathspace

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.jeiel85.breathspace.data.Options
import com.jeiel85.breathspace.data.database.AppDatabase
import com.jeiel85.breathspace.data.database.BreathingSessionEntity
import com.jeiel85.breathspace.data.repository.BreathRepository
import com.jeiel85.breathspace.receiver.ReminderScheduler
import com.jeiel85.breathspace.session.Mood
import com.jeiel85.breathspace.session.MoodAfter
import com.jeiel85.breathspace.session.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class Place { SEA, BREATHE, AFTER, LOG, SETTINGS }

/** 막 끝낸 숨쉬기. [id]는 저장된 기록의 번호로, 끝난 뒤의 기분을 거기에 덧붙인다. */
data class Done(val mood: Mood, val breaths: Int, val seconds: Int, val inhale: Float = 0f, val exhale: Float = 0f, val after: MoodAfter? = null, val id: Long = 0)

class BreathViewModel(application: Application, private val handle: SavedStateHandle) : AndroidViewModel(application) {
    private val repository = AppDatabase.getDatabase(application).let { BreathRepository(it.userPreferencesDao(), it.breathingSessionDao()) }
    val options = Options(application)

    /** 처음에는 null: 아직 읽지 않았다. */
    val records: StateFlow<List<BreathingSessionEntity>?> = repository.allSessionsFlow.map<_, List<BreathingSessionEntity>?> { it }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val seconds: StateFlow<Int> = repository.userPreferencesFlow.map { it.defaultSessionDuration }.stateIn(viewModelScope, SharingStarted.Eagerly, 60)

    val place = MutableStateFlow(Place.SEA)
    var session: Session? = null; private set
    val done = MutableStateFlow<Done?>(null)
    /** 방금 지운 기록. 잠깐 되돌릴 수 있다. */
    val erased = MutableStateFlow<BreathingSessionEntity?>(null)

    init {
        viewModelScope.launch {
            if (!options.adopted) { options.adopt(repository.getUserPreferences()); ReminderScheduler.sync(application) }
        }
        // 숨 쉬던 중에 앱이 밀려났다가 돌아오면, 고른 숨과 남은 시간을 그대로 두고 멈춘 채로 보인다.
        val mood = Mood.fromStored(handle[KIND])
        if (mood != null) { session = Session(mood, handle[SECONDS] ?: 60, handle[ELAPSED] ?: 0L); place.value = Place.BREATHE }
    }

    fun start(mood: Mood = options.choice.value.mood) {
        val length = seconds.value
        session = Session(mood, length).also { it.resume(now()) }
        handle[KIND] = mood.key; handle[SECONDS] = length; handle[ELAPSED] = 0L
        done.value = null; place.value = Place.BREATHE
    }

    fun resume() { session?.resume(now()) }

    fun pause() { val s = session ?: return; s.pause(now()); handle[ELAPSED] = s.elapsed(now()) }

    /** 끝까지 했거나 도중에 그만뒀다. 30초가 안 되면 기록하지 않는다. */
    fun end() {
        val s = session ?: return
        val spent = (s.elapsed(now()) / 1000).toInt(); val whole = s.done(now())
        session = null; handle.remove<String>(KIND)
        if (!whole && spent < LEAST) { place.value = Place.SEA; return }
        val d = Done(s.mood, s.breaths(now()), spent, s.own?.inhaleSeconds ?: 0f, s.own?.exhaleSeconds ?: 0f)
        done.value = d; place.value = Place.AFTER
        viewModelScope.launch {
            val id = repository.insertSession(BreathingSessionEntity(moodBefore = s.mood.key, moodAfter = MoodAfter.UNSURE.key, durationSeconds = spent))
            val now = done.value
            if (now != null && now.copy(after = null) == d) { done.value = now.copy(id = id); now.after?.let { repository.setMoodAfter(id, it.key) } }
        }
    }

    fun feel(mood: MoodAfter) {
        val d = done.value ?: return
        val next = if (d.after == mood) null else mood
        done.value = d.copy(after = next)
        if (d.id > 0) viewModelScope.launch { repository.setMoodAfter(d.id, (next ?: MoodAfter.UNSURE).key) }
    }

    fun go(to: Place) { place.value = to }

    fun choose(mood: Mood) = options.change { it.copy(mood = mood) }
    fun length(seconds: Int) { viewModelScope.launch { repository.setDefaultSessionDuration(seconds) } }

    fun erase(record: BreathingSessionEntity) { erased.value = record; viewModelScope.launch { repository.deleteSession(record.id) } }
    fun restore() { val r = erased.value ?: return; erased.value = null; viewModelScope.launch { repository.insertSession(r) } }
    fun eraseAll() { erased.value = null; viewModelScope.launch { repository.deleteAllSessions() } }

    fun remind(on: Boolean, times: List<Int> = options.choice.value.times) {
        options.change { it.copy(remind = on, times = times.distinct().sorted()) }; ReminderScheduler.sync(getApplication())
    }
    fun tryReminder() = ReminderScheduler.triggerTestNotification(getApplication())

    private fun now() = SystemClock.elapsedRealtime()

    companion object {
        const val LEAST = 30
        private const val KIND = "kind"; private const val SECONDS = "seconds"; private const val ELAPSED = "elapsed"
    }
}
