package com.nexus.controller.controller

import kotlinx.serialization.Serializable

object XboxButtonMask {
    const val DPAD_UP     = 0x0001
    const val DPAD_DOWN   = 0x0002
    const val DPAD_LEFT   = 0x0004
    const val DPAD_RIGHT  = 0x0008
    const val START       = 0x0010
    const val BACK        = 0x0020
    const val L3          = 0x0040
    const val R3          = 0x0080
    const val LB          = 0x0100
    const val RB          = 0x0200
    const val GUIDE       = 0x0400
    const val A           = 0x1000
    const val B           = 0x2000
    const val X           = 0x4000
    const val Y           = 0x8000
}

@Serializable
enum class ResponseCurve { LINEAR, EXPONENTIAL, AGGRESSIVE, PRECISION, FPS_S_CURVE }

@Serializable
data class StickConfig(
    val sensitivityPercent: Float = 100f,
    val sensitivityXPercent: Float = 100f,
    val sensitivityYPercent: Float = 100f,
    val innerDeadzone: Float = 0.04f,
    val outerDeadzone: Float = 0.96f,
    val curve: ResponseCurve = ResponseCurve.LINEAR,
    val smoothingFactor: Float = 0.0f,
    val springBackSpeed: Float = 0.45f,
    val maxOutput: Float = 1.0f,
    val invertX: Boolean = false,
    val invertY: Boolean = false
)

@Serializable
data class TriggerConfig(
    val sensitivityPercent: Float = 100f,
    val innerDeadzone: Float = 0.05f,
    val outerDeadzone: Float = 0.98f,
    val curve: ResponseCurve = ResponseCurve.LINEAR,
    val digitalMode: Boolean = false,
    val digitalThreshold: Float = 0.35f
)

@Serializable
data class ButtonMappingConfig(
    val swapAB: Boolean = false,
    val swapXY: Boolean = false,
    val customRemap: Map<Int, Int> = emptyMap()
) {
    fun resolveMask(physicalMask: Int): Int {
        customRemap[physicalMask]?.let { return it }
        if (swapAB) {
            if (physicalMask == XboxButtonMask.A) return XboxButtonMask.B
            if (physicalMask == XboxButtonMask.B) return XboxButtonMask.A
        }
        if (swapXY) {
            if (physicalMask == XboxButtonMask.X) return XboxButtonMask.Y
            if (physicalMask == XboxButtonMask.Y) return XboxButtonMask.X
        }
        return physicalMask
    }
}

@Serializable
data class ControlPlacement(
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float = 1.0f
)

@Serializable
data class ControllerLayoutConfig(
    val leftHanded: Boolean = false,
    val globalAlpha: Float = 0.96f,
    val joystickScale: Float = 1.0f,
    val buttonScale: Float = 1.0f,
    val placements: Map<String, ControlPlacement> = defaultLandscapePlacements()
) {
    companion object {
        fun defaultLandscapePlacements(): Map<String, ControlPlacement> = mapOf(
            "lb"          to ControlPlacement(0.08f, 0.05f),
            "lt"          to ControlPlacement(0.22f, 0.05f),
            "rt"          to ControlPlacement(0.66f, 0.05f),
            "rb"          to ControlPlacement(0.83f, 0.05f),
            "left_stick"  to ControlPlacement(0.06f, 0.28f),
            "dpad"        to ControlPlacement(0.24f, 0.56f),
            "center"      to ControlPlacement(0.41f, 0.14f),
            "right_stick" to ControlPlacement(0.58f, 0.54f),
            "face_abxy"   to ControlPlacement(0.75f, 0.25f)
        )
    }
}

data class GamepadState(
    val buttons: Int = 0,
    val lx: Float = 0f,
    val ly: Float = 0f,
    val rx: Float = 0f,
    val ry: Float = 0f,
    val lt: Float = 0f,
    val rt: Float = 0f
) {
    companion object {
        val NEUTRAL = GamepadState()
    }
}
