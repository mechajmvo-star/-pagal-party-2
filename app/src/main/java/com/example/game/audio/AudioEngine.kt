package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import com.example.game.data.GameCatalog
import com.example.game.model.SettingsState
import com.example.game.model.VoiceLine
import com.example.game.model.VoiceTrigger
import com.example.game.physics.SoundEvent
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import kotlin.concurrent.thread
import kotlin.math.*

class AudioEngine(private val context: Context) {

    private val ttsLock = Any()
    private val bgmLock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var tts: TextToSpeech? = null
    @Volatile private var ttsReady = false
    @Volatile private var released = false
    @Volatile private var bgmRunning = false
    private var bgmThread: Thread? = null
    @Volatile private var settings = SettingsState()
    @Volatile private var lastVoiceMs = 0L

    private val sampleRate = 22050
    private val sfxBuffers = ConcurrentHashMap<SoundEvent, ShortArray>()
    private val lastSfxMs = ConcurrentHashMap<SoundEvent, Long>()
    private val sfxSlots = Semaphore(3)
    private val sfxExecutor = Executors.newFixedThreadPool(2) { r ->
        Thread(r, "PP2-SFX").apply { isDaemon = true }
    }

    init {
        thread(isDaemon = true, name = "PP2-SfxInit") {
            if (!released) initSfxBuffers()
        }
        mainHandler.postDelayed({
            if (!released) initTts()
        }, 650L)
    }

    fun updateSettings(newSettings: SettingsState, startBgmIfEnabled: Boolean = true) {
        settings = newSettings
        if (settings.musicVolume <= 0.01f) {
            stopMusic()
        } else if (startBgmIfEnabled && !bgmRunning) {
            startMusic()
        }
    }

    private fun initTts() {
        try {
            synchronized(ttsLock) {
                if (released) return
                tts = TextToSpeech(context.applicationContext) { status ->
                    synchronized(ttsLock) {
                        if (released || status != TextToSpeech.SUCCESS) return@synchronized
                        try {
                            val neLocale = Locale.forLanguageTag("ne-NP")
                            var res = tts?.setLanguage(neLocale) ?: TextToSpeech.LANG_MISSING_DATA
                            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                                res = tts?.setLanguage(Locale.forLanguageTag("hi-IN")) ?: TextToSpeech.LANG_MISSING_DATA
                            }
                            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                                tts?.setLanguage(Locale.US)
                            }
                            tts?.setPitch(1.22f)
                            tts?.setSpeechRate(1.08f)
                            ttsReady = true
                        } catch (_: Exception) {
                            ttsReady = false
                        }
                    }
                }
            }
        } catch (_: Exception) {
            ttsReady = false
        }
    }

    fun speakNepaliLine(trigger: VoiceTrigger, force: Boolean = false): VoiceLine {
        val candidates = GameCatalog.nepaliVoiceLines.filter { it.trigger == trigger }
        val line = candidates.randomOrNull() ?: GameCatalog.nepaliVoiceLines.first()
        val now = System.currentTimeMillis()
        if (!released && settings.nepaliVoiceEnabled && settings.voiceVolume > 0.05f && ttsReady && (force || now - lastVoiceMs > 2600L)) {
            lastVoiceMs = now
            synchronized(ttsLock) {
                if (!released && ttsReady) {
                    try {
                        val params = android.os.Bundle().apply {
                            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, settings.voiceVolume.coerceIn(0f, 1f))
                        }
                        tts?.setPitch(if (trigger == VoiceTrigger.FALLING || trigger == VoiceTrigger.HIT) 1.38f else 1.18f)
                        tts?.speak(line.nepaliText, TextToSpeech.QUEUE_FLUSH, params, line.id)
                    } catch (_: Exception) {
                    }
                }
            }
        }
        return line
    }

    fun playSound(event: SoundEvent) {
        if (released || settings.sfxVolume <= 0.02f) return
        val buf = sfxBuffers[event] ?: return
        val now = System.currentTimeMillis()
        val minCooldown = when (event) {
            SoundEvent.FOOTSTEP -> 140L
            SoundEvent.BUMP -> 100L
            else -> 40L
        }
        val prev = lastSfxMs[event] ?: 0L
        if (now - prev < minCooldown) return
        lastSfxMs[event] = now

        if (settings.vibrationEnabled && (event == SoundEvent.HAMMER_HIT || event == SoundEvent.BOUNCE || event == SoundEvent.FALL)) {
            vibrate(if (event == SoundEvent.HAMMER_HIT) 75L else 35L)
        }
        if (!sfxSlots.tryAcquire()) return
        val vol = settings.sfxVolume.coerceIn(0f, 1f)
        try {
            sfxExecutor.execute {
                var track: AudioTrack? = null
                try {
                    if (released) return@execute
                    val minBuf = AudioTrack.getMinBufferSize(
                        sampleRate,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                    ).coerceAtLeast(2048)
                    val neededBytes = buf.size * 2
                    val bufBytes = max(minBuf, neededBytes).let { if (it % 2 == 0) it else it + 1 }
                    val paddedSamples = bufBytes / 2
                    val scaled = ShortArray(paddedSamples) { i ->
                        if (i < buf.size) (buf[i] * vol).toInt().coerceIn(-32767, 32767).toShort() else 0
                    }
                    track = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(bufBytes)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()
                    if (track.state == AudioTrack.STATE_INITIALIZED) {
                        track.write(scaled, 0, scaled.size)
                        track.play()
                        val playMs = ((buf.size * 1000L) / sampleRate) + 45L
                        Thread.sleep(playMs.coerceIn(60L, 900L))
                    }
                } catch (_: Exception) {
                } finally {
                    try {
                        track?.stop()
                    } catch (_: Exception) {}
                    try {
                        track?.release()
                    } catch (_: Exception) {}
                    sfxSlots.release()
                }
            }
        } catch (_: Exception) {
            sfxSlots.release()
        }
    }

    private fun vibrate(ms: Long) {
        try {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vib?.hasVibrator() != true) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(ms)
            }
        } catch (_: Exception) {
        }
    }

    fun startMusic() {
        synchronized(bgmLock) {
            if (released || bgmRunning || settings.musicVolume <= 0.01f) return
            bgmRunning = true
            bgmThread = thread(isDaemon = true, name = "PP2-BGM") {
                val notes = doubleArrayOf(
                    523.25, 659.25, 783.99, 659.25,
                    587.33, 739.99, 880.00, 739.99,
                    659.25, 783.99, 1046.50, 783.99,
                    587.33, 659.25, 523.25, 392.00
                )
                val bass = doubleArrayOf(130.81, 164.81, 146.83, 196.00)
                val beatSamples = sampleRate / 4
                val minBuf = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                    .coerceAtLeast(beatSamples * 2)
                val track = try {
                    AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(max(minBuf, beatSamples * 4))
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()
                } catch (_: Exception) {
                    synchronized(bgmLock) { bgmRunning = false }
                    return@thread
                }

                try {
                    if (track.state != AudioTrack.STATE_INITIALIZED) {
                        synchronized(bgmLock) { bgmRunning = false }
                        return@thread
                    }
                    track.play()
                    val buf = ShortArray(beatSamples)
                    var step = 0
                    while (bgmRunning && !released) {
                        val vol = settings.musicVolume * 0.22f
                        val freq = notes[step % notes.size]
                        val bFreq = bass[(step / 4) % bass.size]
                        for (i in 0 until beatSamples) {
                            val t = i.toDouble() / sampleRate
                            val env = exp(-t * 7.5)
                            val lead = sin(2.0 * Math.PI * freq * t) * 0.55 +
                                sin(4.0 * Math.PI * freq * t) * 0.18
                            val b = sin(2.0 * Math.PI * bFreq * t) * 0.45 * exp(-t * 3.0)
                            val sample = (lead * env + b) * vol * 32767.0
                            buf[i] = sample.toInt().coerceIn(-32767, 32767).toShort()
                        }
                        val written = track.write(buf, 0, buf.size)
                        if (written < 0) break
                        step++
                    }
                } catch (_: Exception) {
                } finally {
                    try { track.stop() } catch (_: Exception) {}
                    try { track.release() } catch (_: Exception) {}
                    synchronized(bgmLock) {
                        if (bgmThread === Thread.currentThread()) bgmRunning = false
                    }
                }
            }
        }
    }

    fun stopMusic() {
        synchronized(bgmLock) {
            bgmRunning = false
            bgmThread = null
        }
    }

    fun release() {
        released = true
        mainHandler.removeCallbacksAndMessages(null)
        stopMusic()
        try {
            sfxExecutor.shutdownNow()
        } catch (_: Exception) {}
        synchronized(ttsLock) {
            ttsReady = false
            try {
                tts?.stop()
                tts?.shutdown()
            } catch (_: Exception) {
            }
            tts = null
        }
    }

    private fun initSfxBuffers() {
        sfxBuffers[SoundEvent.JUMP] = synthSweep(240f, 640f, 0.16f, 0.55f)
        sfxBuffers[SoundEvent.DIVE] = synthSweep(520f, 180f, 0.20f, 0.48f)
        sfxBuffers[SoundEvent.BOUNCE] = synthBoing(190f, 760f, 0.28f)
        sfxBuffers[SoundEvent.HAMMER_HIT] = synthImpact(0.24f)
        sfxBuffers[SoundEvent.BUMP] = synthSweep(180f, 95f, 0.11f, 0.45f)
        sfxBuffers[SoundEvent.FALL] = synthSweep(820f, 140f, 0.42f, 0.45f)
        sfxBuffers[SoundEvent.SPLASH] = synthNoise(0.28f, 0.35f)
        sfxBuffers[SoundEvent.FOOTSTEP] = synthSweep(160f, 90f, 0.045f, 0.20f)
        sfxBuffers[SoundEvent.CHECKPOINT] = synthChime(floatArrayOf(523f, 659f, 784f), 0.30f)
        sfxBuffers[SoundEvent.COUNTDOWN] = synthTone(440f, 0.12f, 0.45f)
        sfxBuffers[SoundEvent.GO] = synthTone(880f, 0.25f, 0.55f)
        sfxBuffers[SoundEvent.VICTORY] = synthChime(floatArrayOf(523f, 659f, 784f, 1046f), 0.65f)
        sfxBuffers[SoundEvent.COIN] = synthChime(floatArrayOf(988f, 1318f), 0.16f)
        sfxBuffers[SoundEvent.GRAB] = synthSweep(300f, 150f, 0.12f, 0.42f)
    }

    private fun synthSweep(f0: Float, f1: Float, dur: Float, amp: Float): ShortArray {
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val f = f0 + (f1 - f0) * u
            phase += 2.0 * Math.PI * f / sampleRate
            val env = sin(u * Math.PI).toFloat()
            out[i] = (sin(phase) * env * amp * 32767).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthBoing(f0: Float, f1: Float, dur: Float): ShortArray {
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val f = f0 + (f1 - f0) * u + sin(u * Math.PI * 10) * 65.0
            phase += 2.0 * Math.PI * f / sampleRate
            val env = (1f - u)
            out[i] = (sin(phase) * env * 0.55 * 32767).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthImpact(dur: Float): ShortArray {
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = java.util.Random(7)
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val env = (1f - u).pow(2f)
            val thump = sin(2.0 * Math.PI * (150.0 - 110.0 * u) * i / sampleRate) * 0.7
            val crunch = (rng.nextDouble() * 2.0 - 1.0) * 0.35
            out[i] = ((thump + crunch) * env * 0.75 * 32767).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthNoise(dur: Float, amp: Float): ShortArray {
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = java.util.Random(19)
        for (i in 0 until n) {
            val u = i.toFloat() / n
            val env = sin(u * Math.PI)
            out[i] = ((rng.nextDouble() * 2.0 - 1.0) * env * amp * 32767).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthTone(freq: Float, dur: Float, amp: Float): ShortArray {
        val n = (sampleRate * dur).toInt()
        return ShortArray(n) { i ->
            val u = i.toFloat() / n
            val env = 1f - u
            (sin(2.0 * Math.PI * freq * i / sampleRate) * env * amp * 32767).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthChime(freqs: FloatArray, dur: Float): ShortArray {
        val n = (sampleRate * dur).toInt()
        val seg = n / freqs.size
        return ShortArray(n) { i ->
            val idx = (i / seg).coerceAtMost(freqs.size - 1)
            val localU = (i % seg).toFloat() / seg
            val env = (1f - localU * 0.75f)
            (sin(2.0 * Math.PI * freqs[idx] * i / sampleRate) * env * 0.5 * 32767).toInt().coerceIn(-32767, 32767).toShort()
        }
    }
}
