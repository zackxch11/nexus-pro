package com.nexus.controller.profiles

import com.nexus.controller.controller.*
import com.nexus.controller.haptics.HapticsConfig
import kotlinx.serialization.Serializable

@Serializable
data class ControllerProfile(
    val id: String,
    val name: String,
    val leftStick: StickConfig = StickConfig(),
    val rightStick: StickConfig = StickConfig(),
    val leftTrigger: TriggerConfig = TriggerConfig(),
    val rightTrigger: TriggerConfig = TriggerConfig(),
    val mapping: ButtonMappingConfig = ButtonMappingConfig(),
    val landscapeLayout: ControllerLayoutConfig = ControllerLayoutConfig(),
    val portraitLayout: ControllerLayoutConfig = ControllerLayoutConfig(),
    val haptics: HapticsConfig = HapticsConfig()
)

object DefaultProfiles {
    fun all(): List<ControllerProfile> = listOf(
        ControllerProfile("default_xbox", "Default Xbox"),
        ControllerProfile(
            "fps", "FPS Competitive",
            leftStick = StickConfig(innerDeadzone = 0.06f, curve = ResponseCurve.AGGRESSIVE),
            rightStick = StickConfig(sensitivityPercent = 125f, innerDeadzone = 0.05f, curve = ResponseCurve.FPS_S_CURVE),
            leftTrigger = TriggerConfig(digitalMode = true, digitalThreshold = 0.25f),
            rightTrigger = TriggerConfig(digitalMode = true, digitalThreshold = 0.20f)
        ),
        ControllerProfile(
            "racing", "Racing Precision",
            leftStick = StickConfig(sensitivityPercent = 85f, innerDeadzone = 0.03f, curve = ResponseCurve.PRECISION, smoothingFactor = 0.25f),
            leftTrigger = TriggerConfig(curve = ResponseCurve.LINEAR, innerDeadzone = 0.02f),
            rightTrigger = TriggerConfig(curve = ResponseCurve.LINEAR, innerDeadzone = 0.02f)
        ),
        ControllerProfile("action", "Action / RPG"),
        ControllerProfile("platformer", "Platformer", leftStick = StickConfig(curve = ResponseCurve.AGGRESSIVE, innerDeadzone = 0.10f)),
        ControllerProfile("custom_1", "Custom 1"),
        ControllerProfile("custom_2", "Custom 2"),
        ControllerProfile("custom_3", "Custom 3")
    )
}
