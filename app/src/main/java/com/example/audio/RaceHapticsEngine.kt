package com.example.audio

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Throttled tactile haptic feedback for landings, obstacle smashes, tire springs, and wheelspin.
 */
class RaceHapticsEngine(context: Context) {
    @Volatile var enabled: Boolean = true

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

    private var lastSlipNanos: Long = 0L
    private var lastImpactNanos: Long = 0L

    fun vibrateImpact(intensity: Float = 0.7f) {
        if (!enabled) return
        val vib = vibrator ?: return
        val now = System.nanoTime()
        if (now - lastImpactNanos < 90_000_000L) return
        lastImpactNanos = now
        try {
            if (!vib.hasVibrator()) return
            val ms = (24L + (intensity.coerceIn(0f, 1f) * 34L)).toLong()
            val amp = (90 + (intensity.coerceIn(0f, 1f) * 165f)).toInt().coerceIn(40, 255)
            vib.vibrate(VibrationEffect.createOneShot(ms, amp))
        } catch (_: Throwable) {
        }
    }

    fun vibrateSpring() {
        if (!enabled) return
        val vib = vibrator ?: return
        try {
            if (!vib.hasVibrator()) return
            vib.vibrate(
                VibrationEffect.createWaveform(
                    longArrayOf(0L, 28L, 24L, 38L),
                    intArrayOf(0, 170, 0, 230),
                    -1
                )
            )
        } catch (_: Throwable) {
        }
    }

    fun vibrateSlip(slipFraction: Float) {
        if (!enabled || slipFraction < 0.34f) return
        val vib = vibrator ?: return
        val now = System.nanoTime()
        if (now - lastSlipNanos < 140_000_000L) return
        lastSlipNanos = now
        try {
            if (!vib.hasVibrator()) return
            val amp = (42 + (slipFraction.coerceIn(0f, 1f) * 65f)).toInt().coerceIn(25, 130)
            vib.vibrate(VibrationEffect.createOneShot(18L, amp))
        } catch (_: Throwable) {
        }
    }
}
