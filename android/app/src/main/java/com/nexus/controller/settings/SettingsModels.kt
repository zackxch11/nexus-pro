package com.nexus.controller.settings

import com.nexus.controller.themes.NexusThemeId
import kotlinx.serialization.Serializable

@Serializable
data class AppSettings(
    val themeId: NexusThemeId = NexusThemeId.NEXUS_CYAN,
    val customAccentArgb: Long = 0xFF00E5FF,
    val targetUpdateRateHz: Int = 60,        // 30, 60, 90, 120
    val adaptiveUpdateMode: Boolean = true,
    val connectionTimeoutMs: Int = 500,
    val autoReconnect: Boolean = true,
    val batterySavingMode: Boolean = false,
    val immersiveFullscreen: Boolean = true,
    val lowLatencyMode: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val highContrastAccessibility: Boolean = false
)
