package com.vera.open.voice

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Tactile haptic resonance feedback tuned for a Jarvis-like fluent voice feel.
 */
class JarvisHaptics(context: Context) {

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    fun pulseWake() {
        vibrateWave(longArrayOf(0, 22, 35, 36), intArrayOf(0, 70, 0, 125))
    }

    fun pulseSpeakingSyllable(intensity: Float = 0.5f) {
        val amp = (32 + intensity.coerceIn(0f, 1f) * 58).toInt()
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createOneShot(18L, if (v.hasAmplitudeControl()) amp else VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    fun pulseActionComplete() {
        vibrateWave(longArrayOf(0, 28, 45, 42), intArrayOf(0, 95, 0, 155))
    }

    fun pulseRejected() {
        vibrateWave(longArrayOf(0, 55, 50, 55), intArrayOf(0, 130, 0, 90))
    }

    fun pulseVideoReady() {
        vibrateWave(longArrayOf(0, 30, 40, 30, 40, 55), intArrayOf(0, 70, 0, 110, 0, 165))
    }

    private fun vibrateWave(timings: LongArray, amplitudes: IntArray) {
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            if (v.hasAmplitudeControl()) {
                v.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                v.vibrate(VibrationEffect.createWaveform(timings, -1))
            }
        }
    }
}
