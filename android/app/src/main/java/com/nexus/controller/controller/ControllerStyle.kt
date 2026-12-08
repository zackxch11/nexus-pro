package com.nexus.controller.controller

import kotlinx.serialization.Serializable

@Serializable
enum class ControllerStyle(val displayName: String, val subtitle: String) {
    ELITE_3D("3D Xbox Elite", "Sculpted 3D metallic domes, depth shadows & cyan rim glow"),
    NEON_CYBER("Neon Cyber HUD", "Translucent cyber-glass rings with high-contrast neon outlines"),
    MINIMAL_PRO("FPS Pro", "Enlarged precision aim stick, rapid triggers & clean HUD"),
    RACING_PRO("Racing Wheel Pro", "Oversized precision steering stick + giant analog throttle & brake")
}
