package com.jeiel85.breathspace.sense

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.annotation.RequiresApi
import com.jeiel85.breathspace.session.BreathPhase

/** 물소리를 스피커나 이어폰으로 낸다. 다른 소리가 끼어들면(전화 등) 스스로 멎는다. */
class TideSound(context: Context) {
    private val manager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val looks = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val onFocus = AudioManager.OnAudioFocusChangeListener { if (it < 0) stop() }
    private val focus = if (Build.VERSION.SDK_INT >= 26) AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(looks).setOnAudioFocusChangeListener(onFocus).build() else null
    @Volatile private var synth: TideSynth? = null

    val playing get() = synth?.on == true

    @Synchronized
    fun start(open: Float) {
        if (playing) return
        @Suppress("DEPRECATION")
        val given = if (Build.VERSION.SDK_INT >= 26) manager.requestAudioFocus(focus!!) else manager.requestAudioFocus(onFocus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        if (given != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        val s = TideSynth(RATE).also { it.open = open }
        synth = s
        Thread({ play(s) }, "tide").start()
    }

    fun follow(open: Float) { synth?.open = open }

    fun mark(phase: BreathPhase) {
        val s = synth ?: return
        when (phase) { BreathPhase.INHALE -> s.inhale(); BreathPhase.EXHALE -> s.exhale(); else -> s.hold() }
    }

    @Synchronized
    fun stop() {
        val s = synth ?: return
        s.on = false; synth = null
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT >= 26) manager.abandonAudioFocusRequest(focus!!) else manager.abandonAudioFocus(onFocus)
    }

    private fun play(s: TideSynth) {
        val least = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val track = try {
            AudioTrack(
                looks, AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build(),
                maxOf(least, FRAMES * 4 * 3), AudioTrack.MODE_STREAM, AudioManager.AUDIO_SESSION_ID_GENERATE,
            )
        } catch (e: IllegalArgumentException) { Log.w("Tide", "소리를 낼 수 없음", e); return }
        if (track.state != AudioTrack.STATE_INITIALIZED) { Log.w("Tide", "소리를 낼 수 없음"); track.release(); return }
        try {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO)
            val f = FloatArray(FRAMES * 2); val b = ShortArray(FRAMES * 2)
            track.play()
            while (!s.silent) {
                s.render(f, FRAMES)
                for (i in b.indices) b[i] = (f[i] * 32000f).toInt().toShort()
                if (track.write(b, 0, b.size) < 0) break
            }
        } catch (e: IllegalStateException) { Log.w("Tide", "소리가 끊김", e) } finally { track.release() }
    }

    private companion object { const val RATE = 44100; const val FRAMES = 1024 }
}

/** 눈을 감아도 숨을 따라갈 수 있게 손끝에 전한다. 들숨에는 차오르고 날숨에는 잦아든다. */
class Pulse(context: Context) {
    private val motor: Vibrator? = if (Build.VERSION.SDK_INT >= 31) (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
    else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
    private val fine = Build.VERSION.SDK_INT >= 26 && motor?.hasAmplitudeControl() == true

    val present get() = motor?.hasVibrator() == true

    fun play(phase: BreathPhase, millis: Long) {
        if (!present) return
        if (!fine) { single(if (phase == BreathPhase.INHALE || phase == BreathPhase.EXHALE) 30 else 14); return }
        if (Build.VERSION.SDK_INT < 26) return
        val beats = beats(phase, millis) ?: return single(16)
        send(VibrationEffect.createWaveform(beats.first, beats.second, -1))
    }

    fun stop() { motor?.cancel() }

    @Suppress("DEPRECATION")
    private fun single(ms: Long) { if (Build.VERSION.SDK_INT >= 26) send(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)) else motor?.vibrate(ms) }

    /** 용도를 밝히지 않으면 터치 반응으로 여겨, 휴대폰의 터치 진동을 꺼 둔 사람에게는 울리지 않는다. */
    @RequiresApi(26)
    private fun send(effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= 33) motor?.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA))
        else @Suppress("DEPRECATION") motor?.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
    }

    companion object {
        /** 떨림의 길이와 세기. 머무는 동안은 한 번만 짧게 떨므로 null. */
        fun beats(phase: BreathPhase, millis: Long): Pair<LongArray, IntArray>? {
            if (phase != BreathPhase.INHALE && phase != BreathPhase.EXHALE) return null
            val n = ((millis - 100) / GAP).toInt().coerceAtLeast(1)
            val times = LongArray(n * 2); val force = IntArray(n * 2)
            for (i in 0 until n) {
                val x = if (n == 1) 1f else i / (n - 1f)
                val rise = if (phase == BreathPhase.INHALE) x else 1 - x
                times[i * 2] = if (i == 0) 0 else GAP - TAP; times[i * 2 + 1] = TAP
                force[i * 2] = 0; force[i * 2 + 1] = (14 + 96 * rise * rise).toInt()
            }
            return times to force
        }
        private const val GAP = 210L
        private const val TAP = 22L
    }
}
