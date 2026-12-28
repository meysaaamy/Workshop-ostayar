package com.workshop.ledger.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Pure native Android audio synth (PCM AudioTrack) + haptic vibration.
 * Supports 3 discrete volume levels (1=low, 2=medium, 3=high) per Stayar v2 soundVolume preference.
 */
object SensoryFeedback {
    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private const val SAMPLE_RATE = 22050

    private fun gainMultiplier(volume: Int): Double = when (volume.coerceIn(1, 3)) {
        1 -> 0.40
        2 -> 0.72
        else -> 1.00
    }

    fun playTick(enabled: Boolean = true, volume: Int = 1) {
        if (!enabled) return
        val gain = gainMultiplier(volume)
        playSynthesizedSamples {
            val durMs = 35
            val count = (SAMPLE_RATE * durMs) / 1000
            val buf = ShortArray(count)
            for (i in 0 until count) {
                val t = i * 1000 / SAMPLE_RATE
                val freq = 760 - (480 * i) / count
                val env = (count - i) * 2600.0 * gain / count
                val phase = (2.0 * PI * freq * i) / SAMPLE_RATE
                val tri = 2.0 / PI * kotlin.math.asin(sin(phase))
                buf[i] = (tri * env).toInt().coerceIn(-32767, 32767).toShort()
                if (t > durMs) break
            }
            buf
        }
    }

    fun playChime(enabled: Boolean = true, volume: Int = 1) {
        if (!enabled) return
        val gain = gainMultiplier(volume)
        playSynthesizedSamples {
            val notes = intArrayOf(523, 659, 784)
            val totalMs = 360
            val count = (SAMPLE_RATE * totalMs) / 1000
            val buf = ShortArray(count)
            val stepSamples = (SAMPLE_RATE * 65) / 1000
            val noteLen = (SAMPLE_RATE * 220) / 1000
            for (idx in notes.indices) {
                val start = idx * stepSamples
                val freq = notes[idx]
                for (j in 0 until noteLen) {
                    val pos = start + j
                    if (pos >= count) break
                    val env = (noteLen - j) * 2800.0 * gain / noteLen
                    val sample = (sin((2.0 * PI * freq * j) / SAMPLE_RATE) * env).toInt()
                    buf[pos] = (buf[pos].toInt() + sample).coerceIn(-32767, 32767).toShort()
                }
            }
            buf
        }
    }

    fun playErrorTone(enabled: Boolean = true, volume: Int = 1) {
        if (!enabled) return
        val gain = gainMultiplier(volume)
        playSynthesizedSamples {
            val durMs = 150
            val count = (SAMPLE_RATE * durMs) / 1000
            val buf = ShortArray(count)
            for (i in 0 until count) {
                val freq = 210 - (65 * i) / count
                val env = (count - i) * 2400.0 * gain / count
                val period = SAMPLE_RATE / freq.coerceAtLeast(1)
                val saw = ((i % period) * 2.0 / period) - 1.0
                buf[i] = (saw * env).toInt().coerceIn(-32767, 32767).toShort()
            }
            buf
        }
    }

    private fun playSynthesizedSamples(builder: () -> ShortArray) {
        audioScope.launch {
            runCatching {
                val samples = builder()
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                val waitMs = (samples.size * 1000L) / SAMPLE_RATE + 40L
                kotlinx.coroutines.delay(waitMs)
                track.stop()
                track.release()
            }
        }
    }

    @Suppress("DEPRECATION")
    fun triggerVibrate(context: Context, ms: Long = 12L, enabled: Boolean = true) {
        if (!enabled) return
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }
}
