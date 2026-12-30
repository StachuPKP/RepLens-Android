package com.local.replens.core

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class HapticsHelper(context: Context) {

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    fun selection() = buzz(12L, 70)

    fun impactLight() = buzz(18L, 110)

    fun setCompleted() = buzz(30L, 180)

    fun success() = pattern(longArrayOf(0, 22, 45, 32), intArrayOf(0, 140, 0, 220))

    fun warning() = pattern(longArrayOf(0, 35, 55, 35), intArrayOf(0, 200, 0, 200))

    /** Strong double buzz when gym rest timer finishes. */
    fun restFinished() = pattern(longArrayOf(0, 90, 120, 140), intArrayOf(0, 255, 0, 255))

    private fun buzz(durationMs: Long, amplitude: Int) {
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
        }
    }

    private fun pattern(timings: LongArray, amplitudes: IntArray) {
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            val effect = if (v.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(timings, amplitudes, -1)
            } else {
                VibrationEffect.createWaveform(timings, -1)
            }
            v.vibrate(effect)
        }
    }
}
