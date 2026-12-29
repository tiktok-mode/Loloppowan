package com.example.audio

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

/**
 * Generates crisp sci-fi PCM sound effects procedurally with zero external audio assets,
 * and triggers Android 13-compatible tactile haptics via VibratorManager.
 */
class FeedbackManager(context: Context) {

    private val appContext = context.applicationContext
    private val sampleRate = 22050
    private val audioExecutor = Executors.newSingleThreadExecutor()

    private val laserPcm: ShortArray = synthesizeSweep(
        startFreq = 1480.0,
        endFreq = 220.0,
        durationMs = 135,
        decay = 4.2,
        amplitude = 0.55,
    )

    private val emptyPcm: ShortArray = synthesizeSweep(
        startFreq = 320.0,
        endFreq = 180.0,
        durationMs = 60,
        decay = 9.0,
        amplitude = 0.35,
    )

    private val reloadPcm: ShortArray = synthesizeSweep(
        startFreq = 260.0,
        endFreq = 980.0,
        durationMs = 360,
        decay = 1.6,
        amplitude = 0.38,
    )

    private val hitBasePcm: ShortArray = synthesizeChord(
        freqs = doubleArrayOf(587.33, 880.0, 1174.66),
        durationMs = 160,
        decay = 5.5,
        amplitude = 0.5,
    )

    private val gameOverPcm: ShortArray = synthesizeFanfare()

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    fun playLaser(soundEnabled: Boolean, vibrationEnabled: Boolean) {
        if (soundEnabled) playPcm(laserPcm)
        if (vibrationEnabled) vibrate(durationMs = 24L, amplitude = 130)
    }

    fun playHit(combo: Int, soundEnabled: Boolean, vibrationEnabled: Boolean) {
        if (soundEnabled) {
            val pitchFactor = (1.0 + (combo.coerceAtMost(8) * 0.055)).coerceAtMost(1.5)
            playPcm(hitBasePcm, playbackRate = (sampleRate * pitchFactor).toInt())
        }
        if (vibrationEnabled) vibrateHitPattern()
    }

    fun playEmpty(soundEnabled: Boolean, vibrationEnabled: Boolean) {
        if (soundEnabled) playPcm(emptyPcm)
        if (vibrationEnabled) vibrate(durationMs = 16L, amplitude = 60)
    }

    fun playReload(soundEnabled: Boolean) {
        if (soundEnabled) playPcm(reloadPcm)
    }

    fun playGameOver(soundEnabled: Boolean, vibrationEnabled: Boolean) {
        if (soundEnabled) playPcm(gameOverPcm)
        if (vibrationEnabled) vibrate(durationMs = 95L, amplitude = 180)
    }

    fun release() {
        audioExecutor.shutdownNow()
    }

    private fun playPcm(samples: ShortArray, playbackRate: Int = sampleRate) {
        audioExecutor.execute {
            var track: AudioTrack? = null
            try {
                val byteSize = samples.size * 2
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
                            .setSampleRate(playbackRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(byteSize)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                val sleepMs = ((samples.size.toLong() * 1000L) / playbackRate) + 40L
                Thread.sleep(sleepMs)
            } catch (_: Throwable) {
                // Safely ignore audio failures on restricted emulators or interrupted threads
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun vibrate(durationMs: Long, amplitude: Int) {
        try {
            val vib = vibrator ?: return
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(durationMs)
            }
        } catch (_: Throwable) {
        }
    }

    private fun vibrateHitPattern() {
        try {
            val vib = vibrator ?: return
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val timings = longArrayOf(0, 28, 30, 42)
                val amplitudes = intArrayOf(0, 175, 0, 240)
                vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(45L)
            }
        } catch (_: Throwable) {
        }
    }

    private fun synthesizeSweep(
        startFreq: Double,
        endFreq: Double,
        durationMs: Int,
        decay: Double,
        amplitude: Double,
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = startFreq + (endFreq - startFreq) * (t * t * 0.6 + t * 0.4)
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-decay * t) * (1.0 - t * 0.25)
            val wave = 0.72 * sin(phase) + 0.28 * sin(phase * 2.0)
            out[i] = (wave * env * amplitude * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeChord(
        freqs: DoubleArray,
        durationMs: Int,
        decay: Double,
        amplitude: Double,
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val env = exp(-decay * t)
            var sum = 0.0
            for (f in freqs) {
                sum += sin(2.0 * PI * f * (i.toDouble() / sampleRate))
            }
            sum /= freqs.size
            out[i] = (sum * env * amplitude * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeFanfare(): ShortArray {
        val notes = listOf(523.25 to 110, 659.25 to 110, 783.99 to 220)
        val totalSamples = notes.sumOf { (sampleRate * it.second) / 1000 }
        val out = ShortArray(totalSamples)
        var offset = 0
        for ((freq, ms) in notes) {
            val count = (sampleRate * ms) / 1000
            for (i in 0 until count) {
                val t = i.toDouble() / count
                val env = exp(-3.0 * t)
                val value = sin(2.0 * PI * freq * (i.toDouble() / sampleRate)) * env * 0.42
                if (offset + i < totalSamples) {
                    out[offset + i] = (value * Short.MAX_VALUE).toInt().toShort()
                }
            }
            offset += count
        }
        return out
    }
}
