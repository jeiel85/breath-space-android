package com.jeiel85.breathspace.session

import kotlin.math.min

/**
 * 한 번의 숨쉬기. 시각은 밖에서 받는다(기기가 켜진 뒤로 흐른 밀리초).
 * 화면을 그리는 스레드와 글을 고치는 스레드가 함께 읽는다.
 */
class Session(val mood: Mood, seconds: Int, banked: Long = 0) {
    val pattern: BreathingPattern? = mood.pattern
    val own: OwnBreath? = if (pattern == null) OwnBreath() else null
    /** 고른 시간. 숨이 중간에 끊기지 않게 마지막 날숨까지로 늘린다. */
    val total: Long = pattern?.whole(seconds * 1000L) ?: (seconds * 1000L)

    @Volatile private var bank = banked.coerceIn(0, total)
    @Volatile private var since = -1L

    val running get() = since >= 0

    fun resume(now: Long) { if (!running) since = now }

    fun pause(now: Long) { bank = elapsed(now); since = -1; own?.release(now) }

    fun elapsed(now: Long): Long { val s = since; return if (s < 0) bank else BreathingTimeline.elapsedMillis(bank, s, now, total) }

    fun left(now: Long) = total - elapsed(now)

    /** 내 숨대로 쉴 때는 들이마시는 도중에 끝내지 않는다. */
    fun done(now: Long) = elapsed(now) >= total && own?.inhaling != true

    fun state(now: Long): BreathPhaseState? = pattern?.stateAt(min(elapsed(now), total - 1))

    fun beat(now: Long, dt: Float): Beat {
        val s = state(now)
        if (s != null) return Beat(Breath.open(s), if (running) Breath.light(s) else Light(2.1f, 0f))
        own!!.step(dt); return Beat(own.open, own.light(now))
    }

    fun breaths(now: Long): Int = pattern?.let { (elapsed(now) / it.cycleMillis).toInt() } ?: own!!.count

    /** 바다 속 깊이(0..1). 가라앉았다가 끝날 즈음 떠오른다. */
    fun depth(now: Long): Float {
        val p = elapsed(now).toFloat() / total
        fun s(a: Float, b: Float) = ((p - a) / (b - a)).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        return s(0f, 0.35f) * (1 - s(0.80f, 1f))
    }
}
