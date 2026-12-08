package com.nexus.controller.controller

import kotlin.math.*

/**
 * Pure, drift-free 360-degree analog joystick & trigger math engine.
 * Implements radial deadzones, outer deadzones, 5 response curves (incl. FPS S-curve),
 * independent X/Y sensitivity, axis inversion, smoothing, spring-back, and strict clamping.
 */
object AnalogMathEngine {

    fun applyResponseCurve(magnitude: Float, curve: ResponseCurve): Float {
        val m = magnitude.coerceIn(0f, 1f)
        return when (curve) {
            ResponseCurve.LINEAR      -> m
            ResponseCurve.EXPONENTIAL -> m.pow(2.2f)
            ResponseCurve.AGGRESSIVE  -> m.pow(0.65f)
            ResponseCurve.PRECISION   -> 0.35f * m + 0.65f * m.pow(3.0f)
            ResponseCurve.FPS_S_CURVE -> {
                // Fine micro-aiming near center, fast turn acceleration near outer rim
                val t = m * m * (3f - 2f * m)
                (0.25f * m + 0.75f * t).coerceIn(0f, 1f)
            }
        }
    }

    fun processStick(
        rawX: Float,
        rawY: Float,
        prevX: Float,
        prevY: Float,
        isTouched: Boolean,
        cfg: StickConfig
    ): Pair<Float, Float> {
        if (!rawX.isFinite() || !rawY.isFinite()) return 0f to 0f

        if (!isTouched) {
            // Smooth spring-back to zero with anti-drift snap
            val decay = (1f - cfg.springBackSpeed.coerceIn(0.05f, 1f))
            val nx = prevX * decay
            val ny = prevY * decay
            return if (hypot(nx, ny) < 0.005f) 0f to 0f else nx to ny
        }

        val inner = cfg.innerDeadzone.coerceIn(0f, 0.50f)
        val outer = cfg.outerDeadzone.coerceIn(inner + 0.05f, 1.0f)
        val rawMag = hypot(rawX, rawY)
        if (rawMag <= inner) return 0f to 0f

        val normalizedMag = ((rawMag - inner) / (outer - inner)).coerceIn(0f, 1f)
        val curvedMag = applyResponseCurve(normalizedMag, cfg.curve)

        val dirX = rawX / rawMag
        val dirY = rawY / rawMag

        val globalSens = cfg.sensitivityPercent.coerceIn(1f, 200f) / 100f
        val sensX = (cfg.sensitivityXPercent.coerceIn(1f, 200f) / 100f) * globalSens
        val sensY = (cfg.sensitivityYPercent.coerceIn(1f, 200f) / 100f) * globalSens

        var outX = dirX * curvedMag * sensX
        var outY = dirY * curvedMag * sensY

        if (cfg.invertX) outX = -outX
        if (cfg.invertY) outY = -outY

        val maxOut = cfg.maxOutput.coerceIn(0.1f, 1.0f)
        val outMag = hypot(outX, outY)
        if (outMag > maxOut) {
            outX = (outX / outMag) * maxOut
            outY = (outY / outMag) * maxOut
        }

        // Exponential smoothing
        val alpha = 1f - cfg.smoothingFactor.coerceIn(0f, 0.85f)
        val finalX = (prevX + (outX - prevX) * alpha).coerceIn(-1f, 1f)
        val finalY = (prevY + (outY - prevY) * alpha).coerceIn(-1f, 1f)
        return finalX to finalY
    }

    fun processTrigger(rawValue: Float, cfg: TriggerConfig): Float {
        if (!rawValue.isFinite()) return 0f
        val v = rawValue.coerceIn(0f, 1f)
        if (cfg.digitalMode) {
            return if (v >= cfg.digitalThreshold.coerceIn(0.05f, 0.95f)) 1f else 0f
        }
        val inner = cfg.innerDeadzone.coerceIn(0f, 0.5f)
        val outer = cfg.outerDeadzone.coerceIn(inner + 0.05f, 1.0f)
        if (v <= inner) return 0f
        val norm = ((v - inner) / (outer - inner)).coerceIn(0f, 1f)
        val curved = applyResponseCurve(norm, cfg.curve)
        val sens = cfg.sensitivityPercent.coerceIn(1f, 200f) / 100f
        return (curved * sens).coerceIn(0f, 1f)
    }
}
