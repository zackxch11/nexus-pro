package com.nexus.controller.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Hardware-backed Android haptic engine using VibratorManager (API 31+) with
 * graceful fallback on API 26-30 and amplitude capability detection.
 * Note: Provides local tactile feedback on touch input; does not claim Xbox host rumble
 * without an implemented reverse-direction rumble transport.
 */
class NexusHapticEngine(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        mgr?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    val hasVibrator: Boolean = vibrator?.hasVibrator() == true
    val hasAmplitudeControl: Boolean = vibrator?.hasAmplitudeControl() == true

    fun trigger(event: HapticControlEvent, config: HapticsConfig) {
        if (!hasVibrator || !config.masterEnabled || config.globalIntensityPercent <= 0) return
        val tuning = config.effects[event] ?: return
        if (!tuning.enabled) return

        val batteryFactor = if (config.batterySavingMode) 0.45f else 1.0f
        val effectiveDuration = (tuning.durationMs * config.globalDurationScale * batteryFactor)
            .toLong().coerceIn(5L, 250L)

        val rawAmp = (255f * (config.globalIntensityPercent / 100f) * (tuning.intensityPercent / 100f) * batteryFactor)
            .toInt().coerceIn(1, 255)
        val amp = if (hasAmplitudeControl) rawAmp else VibrationEffect.DEFAULT_AMPLITUDE

        val effect = when (tuning.pattern) {
            HapticPattern.SHORT_PULSE, HapticPattern.CRISP_CLICK ->
                VibrationEffect.createOneShot(effectiveDuration, amp)
            HapticPattern.LONG_PULSE, HapticPattern.HEAVY_THUMP ->
                VibrationEffect.createOneShot((effectiveDuration * 1.8f).toLong().coerceAtMost(300L), amp)
            HapticPattern.DOUBLE_PULSE ->
                VibrationEffect.createWaveform(
                    longArrayOf(0L, effectiveDuration, 35L, effectiveDuration),
                    intArrayOf(0, amp, 0, amp),
                    -1
                )
        }
        vibrator?.vibrate(effect)
    }

    fun testPulse(config: HapticsConfig) = trigger(HapticControlEvent.CONNECTED, config)
}
