package com.jeiel85.breathspace.session

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** 갓과 촉수를 지나는 빛. [at]은 0 꼭대기, 1 갓 끝, 2 촉수 끝. */
data class Light(val at: Float, val strength: Float)

/** 이 순간의 숨: 부푼 정도와 지나는 빛. */
class Beat(val open: Float, val light: Light)

/** 숨의 모양. 해파리, 소리, 진동, 글이 모두 이것 하나를 본다. */
object Breath {
    private fun ease(x: Float) = 0.5f - 0.5f * cos(PI * x).toFloat()

    /** 부푼 정도(0..1). 들숨에 부풀고 날숨에 오므라든다. */
    fun open(state: BreathPhaseState): Float = when (state.phase) {
        BreathPhase.INHALE -> ease(state.progress)
        BreathPhase.HOLD_FULL -> 1f
        BreathPhase.EXHALE -> 1f - ease(state.progress)
        BreathPhase.HOLD_EMPTY -> 0f
    }

    /** 들숨에는 빛이 촉수 끝에서 꼭대기로 모이고, 날숨에는 꼭대기에서 끝으로 흘러 나간다. */
    fun light(state: BreathPhaseState): Light {
        val x = state.progress
        return when (state.phase) {
            BreathPhase.INHALE -> Light(1.9f * (1 - x), sin(PI * x).toFloat())
            BreathPhase.HOLD_FULL -> Light(0f, 0.35f)
            BreathPhase.EXHALE -> Light(2.1f * x, sin(PI * min(1f, x * 1.05f)).toFloat())
            BreathPhase.HOLD_EMPTY -> Light(2.1f, 0f)
        }
    }

    /** 지금 단계가 끝나기까지 남은 초. 화면에 세어 보인다. */
    fun count(pattern: BreathingPattern, state: BreathPhaseState): Int {
        val length = pattern.seconds(state.phase)
        return (length - (state.progress * length).toInt()).coerceIn(1, maxOf(1, length))
    }
}

/**
 * 내 숨대로 쉴 때의 숨. 누르는 동안 들이마시고 떼면 내쉰다.
 * 한 번의 들숨과 날숨 길이를 재어 나중에 알려 준다.
 */
class OwnBreath {
    var open = 0f; private set
    var inhaling = false; private set
    private var since = 0L
    private var started = false
    private var inhale = 0L
    private val breaths = ArrayList<Pair<Long, Long>>()

    /** 끝까지 마친 숨의 수. */
    val count get() = breaths.size
    val inhaleSeconds get() = if (breaths.isEmpty()) 0f else breaths.map { it.first }.average().toFloat() / 1000
    val exhaleSeconds get() = if (breaths.isEmpty()) 0f else breaths.map { it.second }.average().toFloat() / 1000

    fun press(now: Long) {
        if (inhaling) return
        // 손이 떨려 잠깐 뗀 것은 숨으로 세지 않는다.
        if (started && inhale >= SHORT && now - since >= SHORT) breaths += inhale to now - since
        inhaling = true; started = true; since = now
    }

    fun release(now: Long) {
        if (!inhaling) return
        inhaling = false; inhale = now - since; since = now
    }

    /** 숨쉬기를 멈춘다. 마치지 못한 숨은 버려서, 멈춰 있던 시간이 날숨 길이로 세어지지 않게 한다. */
    fun rest() { inhaling = false; started = false; inhale = 0 }

    /** 부푸는 빠르기는 4초에 가득, 오므라드는 빠르기는 6초에 다 비우는 정도. 끝에 가까울수록 느려진다. */
    fun step(dt: Float) {
        val goal = if (inhaling) 1f else 0f
        val rate = if (inhaling) 0.62f else 0.42f
        open += (goal - open) * (1 - kotlin.math.exp(-dt * rate * 1.6f))
    }

    fun light(now: Long): Light {
        val x = ((now - since) / if (inhaling) 4000f else 6000f).coerceIn(0f, 1f)
        if (!started) return Light(2.1f, 0f)
        return Breath.light(BreathPhaseState(if (inhaling) BreathPhase.INHALE else BreathPhase.EXHALE, x))
    }

    private companion object { const val SHORT = 500L }
}

/** 지난 몇 초의 숨. 갓의 움직임이 촉수 끝까지 늦게 전해지는 것을 그리려면 지난 값이 있어야 한다. */
class Trace(first: Float = 0f) {
    private val time = FloatArray(SIZE) { -1e6f }
    private val value = FloatArray(SIZE) { first }
    private var head = 0

    fun put(at: Float, open: Float) { head = (head + 1) % SIZE; time[head] = at; value[head] = open }

    fun at(t: Float): Float {
        var i = head; var later = head
        repeat(SIZE) {
            if (time[i] <= t) {
                val gap = time[later] - time[i]
                return if (i == later || gap <= 0f) value[i] else value[i] + (value[later] - value[i]) * ((t - time[i]) / gap).coerceIn(0f, 1f)
            }
            later = i; i = (i + SIZE - 1) % SIZE
        }
        return value[later]
    }

    /** 셰이더에 넘길 모양: 0.12초 간격으로 [부푼 정도, 몸의 높이] 33쌍. 몸은 숨보다 반 초 늦게 오르내린다. */
    fun history(now: Float, out: FloatArray = FloatArray(66)): FloatArray {
        for (i in 0 until 33) { val t = now - i * 0.12f; out[i * 2] = at(t); out[i * 2 + 1] = 0.34f * (0.5f - at(t - 0.5f)) }
        return out
    }

    private companion object { const val SIZE = 720 }
}
