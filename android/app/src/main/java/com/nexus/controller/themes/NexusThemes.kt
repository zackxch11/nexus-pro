package com.nexus.controller.themes

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

@Serializable
enum class NexusThemeId {
    ROBOT_WHITE,
    CARBON_BLACK,
    NEXUS_CYAN,
    ASTRAL_PURPLE,
    PULSE_RED,
    SHOCK_BLUE,
    ELECTRIC_VOLT,
    VELOCITY_GREEN,
    DEEP_PINK,
    ARCTIC_BLUE,
    PURE_BLACK,
    CUSTOM
}

data class NexusPalette(
    val id: NexusThemeId,
    val name: String,
    val background: Color,
    val surface: Color,
    val glassSurface: Color,
    val accent: Color,
    val secondaryAccent: Color,
    val border: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val stickDish: Color = Color(0xFF14171D),
    val faceDome: Color = Color(0xFF141820),
    val isLight: Boolean = false
)

object NexusThemes {
    fun getPalette(id: NexusThemeId, customAccentArgb: Long = 0xFF00E5FF): NexusPalette = when (id) {
        NexusThemeId.ROBOT_WHITE -> NexusPalette(
            id, "Robot White (Xbox)", Color(0xFFECEFF4), Color(0xFFFFFFFF), Color(0xF0F7F9FC),
            Color(0xFF107C10), Color(0xFF2D333B), Color(0xFFCFD6E0), Color(0xFF111418), Color(0xFF5A6577),
            stickDish = Color(0xFF181B20), faceDome = Color(0xFF16191F), isLight = true
        )
        NexusThemeId.CARBON_BLACK -> NexusPalette(
            id, "Carbon Black", Color(0xFF101216), Color(0xFF1A1D24), Color(0xE0212630),
            Color(0xFF107C10), Color(0xFF9EA7B3), Color(0xFF303642), Color(0xFFF5F7FA), Color(0xFF8B949E)
        )
        NexusThemeId.NEXUS_CYAN -> NexusPalette(
            id, "NEXUS Cyan", Color(0xFF0A0E17), Color(0xFF121926), Color(0xCC182235),
            Color(0xFF00E5FF), Color(0xFF7CEBFF), Color(0xFF263650), Color(0xFFF0F6FC), Color(0xFF8EA0B8)
        )
        NexusThemeId.ASTRAL_PURPLE -> NexusPalette(
            id, "Astral Purple", Color(0xFF190E29), Color(0xFF2A1845), Color(0xCC38215C),
            Color(0xFFC084FC), Color(0xFFE9D5FF), Color(0xFF543382), Color(0xFFFAF5FF), Color(0xFFBFA8DC)
        )
        NexusThemeId.PULSE_RED -> NexusPalette(
            id, "Pulse Red", Color(0xFF220A0E), Color(0xFF3A1018), Color(0xCC4D1620),
            Color(0xFFFF2E4C), Color(0xFFFF8597), Color(0xFF7A2231), Color(0xFFFFF1F3), Color(0xFFD89AA4)
        )
        NexusThemeId.SHOCK_BLUE -> NexusPalette(
            id, "Shock Blue", Color(0xFF081936), Color(0xFF0E2B5C), Color(0xCC143C7D),
            Color(0xFF38BDF8), Color(0xFFBAE6FD), Color(0xFF2255A4), Color(0xFFF0F9FF), Color(0xFF9DC3E6)
        )
        NexusThemeId.ELECTRIC_VOLT -> NexusPalette(
            id, "Electric Volt", Color(0xFF1C2105), Color(0xFF2D3608), Color(0xCC3E4A0B),
            Color(0xFFD4FF00), Color(0xFFEEFF80), Color(0xFF6B7D14), Color(0xFFFAFFE6), Color(0xFFC0CC8A)
        )
        NexusThemeId.VELOCITY_GREEN -> NexusPalette(
            id, "Velocity Green", Color(0xFF071F0E), Color(0xFF0E381A), Color(0xCC144D24),
            Color(0xFF22C55E), Color(0xFF86EFAC), Color(0xFF1F6E35), Color(0xFFECFDF5), Color(0xFF94C9A5)
        )
        NexusThemeId.DEEP_PINK -> NexusPalette(
            id, "Deep Pink", Color(0xFF29091B), Color(0xFF42102B), Color(0xCC59163A),
            Color(0xFFFF3D9A), Color(0xFFFF99CC), Color(0xFF852256), Color(0xFFFFF0F7), Color(0xFFDB9BB9)
        )
        NexusThemeId.ARCTIC_BLUE -> NexusPalette(
            id, "Arctic Ice", Color(0xFF091522), Color(0xFF12263A), Color(0xCC1B3854),
            Color(0xFF40C4FF), Color(0xFFB3E5FC), Color(0xFF2C557D), Color(0xFFF0F9FF), Color(0xFF93B3CE)
        )
        NexusThemeId.PURE_BLACK -> NexusPalette(
            id, "AMOLED Pure Black", Color(0xFF000000), Color(0xFF0B0B0B), Color(0xCC161616),
            Color(0xFF00E5FF), Color(0xFFFFFFFF), Color(0xFF262626), Color(0xFFFFFFFF), Color(0xFF888888)
        )
        NexusThemeId.CUSTOM -> {
            val accent = Color(customAccentArgb)
            NexusPalette(
                id, "Custom Color", Color(0xFF0C1018), Color(0xFF151C2B), Color(0xCC1C263B),
                accent, accent.copy(alpha = 0.7f), accent.copy(alpha = 0.35f), Color(0xFFF2F6FC), Color(0xFF91A3BC)
            )
        }
    }
}
