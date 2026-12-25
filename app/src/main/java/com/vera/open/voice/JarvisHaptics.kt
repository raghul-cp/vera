package com.vera.open.voice

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Rich tactile haptic resonance engine tuned for a Stark JARVIS physical feel.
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
        vibrateWave(longArrayOf(0, 26, 30, 42), intArrayOf(0, 95, 0, 165))
    }

    fun pulseSpeakingSyllable(intensity: Float = 0.55f) {
        val amp = (55 + intensity.coerceIn(0f, 1f) * 95).toInt()
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createOneShot(22L, if (v.hasAmplitudeControl()) amp else VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    fun pulseApprovalNeeded() {
        vibrateWave(longArrayOf(0, 45, 70, 45, 70, 60), intArrayOf(0, 130, 0, 150, 0, 195))
    }

    fun pulseActionComplete() {
        vibrateWave(longArrayOf(0, 32, 42, 48), intArrayOf(0, 125, 0, 195))
    }

    fun pulseRejected() {
        vibrateWave(longArrayOf(0, 70, 50, 70), intArrayOf(0, 180, 0, 110))
    }

    fun pulseVideoReady() {
        vibrateWave(longArrayOf(0, 35, 38, 35, 38, 65), intArrayOf(0, 95, 0, 145, 0, 210))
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
