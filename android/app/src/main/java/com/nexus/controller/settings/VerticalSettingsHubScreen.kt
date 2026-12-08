package com.nexus.controller.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.controller.themes.NexusPalette

private data class SettingsHubItem(val route: String, val title: String, val subtitle: String)

@Composable
fun VerticalSettingsHubScreen(
    connectionSummary: String,
    palette: NexusPalette,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val items = listOf(
        SettingsHubItem("connect", "Connect to PC (QR Scan / Wi-Fi / Bluetooth)", connectionSummary),
        SettingsHubItem("edit_drag", "Move Buttons on Controller (Drag & Drop)", "Drag any stick, D-pad, trigger or button anywhere on screen"),
        SettingsHubItem("layout", "Controller Styles & Size", "Switch 3D Xbox Series, Cyber HUD, FPS Pro, Racing Pro, opacity & size"),
        SettingsHubItem("themes", "Themes & Controller Colors (12 Themes)", "Robot White, Carbon Black, Astral Purple, Pulse Red, Shock Blue & more"),
        SettingsHubItem("calibration", "Sticks & Triggers Calibration", "Sensitivity 1-200%, deadzones, 5 response curves & live visualizer"),
        SettingsHubItem("mapping", "Button Mapping", "Swap A/B, swap X/Y, custom remaps & restore defaults"),
        SettingsHubItem("haptics", "Haptics Studio", "Per-button vibration intensity, presets & hardware test"),
        SettingsHubItem("profiles", "Controller Profiles", "Default Xbox, FPS, Racing, Action, Platformer & Custom 1-3"),
        SettingsHubItem("settings", "Performance & Battery", "30/60/90/120 Hz update rate, adaptive mode & battery saver")
    )

    Column(Modifier.fillMaxSize().background(palette.background).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← Back to Controller", color = palette.accent, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.weight(1f))
            Text("NEXUS Settings", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                        .clickable { onNavigate(item.route) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, color = palette.textPrimary, fontWeight = FontWeight.Bold)
                        Text(item.subtitle, color = palette.textMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("›", color = palette.accent, style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
    }
}
