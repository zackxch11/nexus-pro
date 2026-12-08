package com.nexus.controller.haptics

import kotlinx.serialization.Serializable

@Serializable
enum class HapticPreset { SOFT, BALANCED, STRONG, GAMING, COMPETITIVE, CUSTOM }

@Serializable
enum class HapticPattern { SHORT_PULSE, DOUBLE_PULSE, LONG_PULSE, CRISP_CLICK, HEAVY_THUMP }

@Serializable
enum class HapticControlEvent {
    BUTTON_A, BUTTON_B, BUTTON_X, BUTTON_Y,
    DPAD, BUMPER, TRIGGER, STICK_CLICK,
    CONNECTED, DISCONNECTED, MENU_INTERACTION
}

@Serializable
data class EffectTuning(
    val enabled: Boolean = true,
    val durationMs: Long = 18L,
    val intensityPercent: Int = 70,
    val pattern: HapticPattern = HapticPattern.SHORT_PULSE
)

@Serializable
data class HapticsConfig(
    val masterEnabled: Boolean = true,
    val globalIntensityPercent: Int = 80,
    val globalDurationScale: Float = 1.0f,
    val batterySavingMode: Boolean = false,
    val preset: HapticPreset = HapticPreset.GAMING,
    val effects: Map<HapticControlEvent, EffectTuning> = defaultEffects()
) {
    companion object {
        fun defaultEffects(): Map<HapticControlEvent, EffectTuning> = mapOf(
            HapticControlEvent.BUTTON_A to EffectTuning(true, 16, 75, HapticPattern.SHORT_PULSE),
            HapticControlEvent.BUTTON_B to EffectTuning(true, 18, 75, HapticPattern.SHORT_PULSE),
            HapticControlEvent.BUTTON_X to EffectTuning(true, 16, 70, HapticPattern.SHORT_PULSE),
            HapticControlEvent.BUTTON_Y to EffectTuning(true, 18, 70, HapticPattern.SHORT_PULSE),
            HapticControlEvent.DPAD to EffectTuning(true, 14, 65, HapticPattern.CRISP_CLICK),
            HapticControlEvent.BUMPER to EffectTuning(true, 20, 80, HapticPattern.CRISP_CLICK),
            HapticControlEvent.TRIGGER to EffectTuning(true, 26, 85, HapticPattern.HEAVY_THUMP),
            HapticControlEvent.STICK_CLICK to EffectTuning(true, 24, 90, HapticPattern.DOUBLE_PULSE),
            HapticControlEvent.CONNECTED to EffectTuning(true, 45, 90, HapticPattern.DOUBLE_PULSE),
            HapticControlEvent.DISCONNECTED to EffectTuning(true, 65, 80, HapticPattern.LONG_PULSE),
            HapticControlEvent.MENU_INTERACTION to EffectTuning(true, 10, 45, HapticPattern.SHORT_PULSE)
        )

        fun forPreset(preset: HapticPreset): HapticsConfig = when (preset) {
            HapticPreset.SOFT -> HapticsConfig(globalIntensityPercent = 35, globalDurationScale = 0.75f, preset = preset)
            HapticPreset.BALANCED -> HapticsConfig(globalIntensityPercent = 65, globalDurationScale = 1.0f, preset = preset)
            HapticPreset.STRONG -> HapticsConfig(globalIntensityPercent = 95, globalDurationScale = 1.25f, preset = preset)
            HapticPreset.GAMING -> HapticsConfig(globalIntensityPercent = 85, globalDurationScale = 1.05f, preset = preset)
            HapticPreset.COMPETITIVE -> HapticsConfig(globalIntensityPercent = 70, globalDurationScale = 0.65f, preset = preset)
            HapticPreset.CUSTOM -> HapticsConfig(preset = preset)
        }
    }
}
