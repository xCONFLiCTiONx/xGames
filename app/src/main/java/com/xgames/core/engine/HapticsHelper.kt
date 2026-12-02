package com.xgames.core.engine

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Tactile haptic feedback helper with tuned arcade pulse profiles.
 */
class HapticsHelper(context: Context, private val scoreStore: GameScoreStore) {
    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            mgr?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Throwable) {
        null
    }

    fun tick() = pulse(durationMs = 10L, amplitude = 48)
    fun rotate() = pulse(durationMs = 14L, amplitude = 72)
    fun lock() = pulse(durationMs = 18L, amplitude = 90)
    fun hardDrop() = pulse(durationMs = 28L, amplitude = 175)

    fun lineClear(lines: Int) {
        if (!scoreStore.hapticsEnabled) return
        val v = vibrator ?: return
        try {
            if (lines >= 4) {
                val timings = longArrayOf(0, 28, 35, 42, 30, 55)
                val amps = intArrayOf(0, 180, 0, 220, 0, 255)
                v.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
            } else {
                pulse(durationMs = 22L + lines * 8L, amplitude = (120 + lines * 35).coerceAtMost(240))
            }
        } catch (_: Throwable) {
        }
    }

    fun gameOver() {
        if (!scoreStore.hapticsEnabled) return
        val v = vibrator ?: return
        try {
            val timings = longArrayOf(0, 40, 45, 70)
            val amps = intArrayOf(0, 140, 0, 200)
            v.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
        } catch (_: Throwable) {
        }
    }

    private fun pulse(durationMs: Long, amplitude: Int) {
        if (!scoreStore.hapticsEnabled) return
        val v = vibrator ?: return
        try {
            if (!v.hasVibrator()) return
            val amp = if (v.hasAmplitudeControl()) amplitude.coerceIn(1, 255) else VibrationEffect.DEFAULT_AMPLITUDE
            v.vibrate(VibrationEffect.createOneShot(durationMs, amp))
        } catch (_: Throwable) {
        }
    }
}
