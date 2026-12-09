package com.example.alter.engine.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-asset procedural PCM audio & haptic feedback engine.
 * Synthesizes clean tones & transients via Android AudioTrack off the main thread
 * and safely no-ops under headless JVM / Robolectric test environments.
 */
class SoundAndHapticsEngine(context: Context) {

    @Volatile var soundEnabled: Boolean = true
    @Volatile var hapticsEnabled: Boolean = true

    private val appContext = context.applicationContext
    private val audioExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "alter-sfx").apply { isDaemon = true }
    }

    private val vibrator: Vibrator? by lazy {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val mgr = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                mgr?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    fun playJump() {
        playToneAsync(startHz = 210f, endHz = 540f, durationMs = 115, gain = 0.24f)
        vibrateMs(18L, 70)
    }

    fun playPulseShockwave() {
        playPulseAsync()
        vibrateMs(55L, 210)
    }

    fun playBuildPlace() {
        playToneAsync(startHz = 520f, endHz = 780f, durationMs = 85, gain = 0.22f)
        vibrateMs(22L, 110)
    }

    fun playCardActivate(isSynergy: Boolean = false) {
        if (isSynergy) {
            playChordAsync(floatArrayOf(440f, 554.37f, 659.25f, 880f), durationMs = 240, gain = 0.22f)
            vibrateMs(35L, 160)
        } else {
            playChordAsync(floatArrayOf(392f, 523.25f, 659.25f), durationMs = 180, gain = 0.20f)
            vibrateMs(25L, 120)
        }
    }

    fun playPortalTravel() {
        playToneAsync(startHz = 320f, endHz = 980f, durationMs = 300, gain = 0.26f)
        vibrateMs(48L, 180)
    }

    fun playFractureImpact() {
        playNoiseBurstAsync(durationMs = 135, baseHz = 360f, gain = 0.24f)
        vibrateMs(32L, 175)
    }

    fun playVehicleIgnition() {
        playToneAsync(startHz = 82f, endHz = 164f, durationMs = 175, gain = 0.25f)
        vibrateMs(28L, 130)
    }

    private fun vibrateMs(ms: Long, amplitude: Int) {
        if (!hapticsEnabled) return
        runCatching {
            val vib = vibrator ?: return
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(ms, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(ms)
            }
        }
    }

    private fun playToneAsync(startHz: Float, endHz: Float, durationMs: Int, gain: Float) {
        if (!soundEnabled) return
        audioExecutor.execute {
            val sampleRate = 22050
            val count = (sampleRate * durationMs) / 1000
            if (count <= 0) return@execute
            val samples = ShortArray(count)
            var phase = 0.0
            for (i in 0 until count) {
                val t = i.toFloat() / count
                val hz = startHz + (endHz - startHz) * t
                phase += (2.0 * PI * hz) / sampleRate
                val env = exp(-3.4 * t) * (1.0 - exp(-28.0 * t))
                val v = sin(phase) * env * gain
                samples[i] = (v * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            emitStaticTrack(sampleRate, samples)
        }
    }

    private fun playChordAsync(freqs: FloatArray, durationMs: Int, gain: Float) {
        if (!soundEnabled) return
        audioExecutor.execute {
            val sampleRate = 22050
            val count = (sampleRate * durationMs) / 1000
            if (count <= 0) return@execute
            val samples = ShortArray(count)
            val norm = 1.0 / freqs.size.coerceAtLeast(1)
            for (i in 0 until count) {
                val t = i.toDouble() / count
                val env = exp(-2.8 * t) * (1.0 - exp(-35.0 * t))
                var sum = 0.0
                for (f in freqs) {
                    sum += sin(2.0 * PI * f * (i.toDouble() / sampleRate))
                }
                val v = sum * norm * env * gain
                samples[i] = (v * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            emitStaticTrack(sampleRate, samples)
        }
    }

    private fun playPulseAsync() {
        if (!soundEnabled) return
        audioExecutor.execute {
            val sampleRate = 22050
            val durationMs = 230
            val count = (sampleRate * durationMs) / 1000
            val samples = ShortArray(count)
            val rng = Random(42)
            var phase = 0.0
            for (i in 0 until count) {
                val t = i.toDouble() / count
                val hz = 140.0 * (1.0 - 0.7 * t)
                phase += (2.0 * PI * hz) / sampleRate
                val env = exp(-4.2 * t)
                val noise = (rng.nextDouble() * 2.0 - 1.0) * 0.25 * exp(-10.0 * t)
                val v = (sin(phase) * 0.85 + noise) * env * 0.30
                samples[i] = (v * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            emitStaticTrack(sampleRate, samples)
        }
    }

    private fun playNoiseBurstAsync(durationMs: Int, baseHz: Float, gain: Float) {
        if (!soundEnabled) return
        audioExecutor.execute {
            val sampleRate = 22050
            val count = (sampleRate * durationMs) / 1000
            val samples = ShortArray(count)
            val rng = Random(System.nanoTime())
            for (i in 0 until count) {
                val t = i.toDouble() / count
                val env = exp(-7.5 * t)
                val ring = sin(2.0 * PI * baseHz * (i.toDouble() / sampleRate)) * 0.45
                val crack = (rng.nextDouble() * 2.0 - 1.0) * 0.55
                val v = (ring + crack) * env * gain
                samples[i] = (v * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            emitStaticTrack(sampleRate, samples)
        }
    }

    private fun emitStaticTrack(sampleRate: Int, samples: ShortArray) {
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val format = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val track = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2)
                .build()
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep((samples.size * 1000L / sampleRate) + 30L)
            track.stop()
            track.release()
        }
    }

    fun release() {
        runCatching { audioExecutor.shutdownNow() }
    }
}
