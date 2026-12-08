package com.nexus.controller.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.controller.themes.NexusPalette

@Composable
fun SettingsScreen(
    settings: AppSettings,
    palette: NexusPalette,
    onUpdate: (AppSettings) -> Unit,
    onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(palette.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back", color = palette.accent) }
            Text("Performance, Battery & Safety Settings", color = palette.textPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        Text("Input Update Rate (Hz)", color = palette.textPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(30, 60, 90, 120).forEach { hz ->
                FilterChip(
                    selected = settings.targetUpdateRateHz == hz,
                    onClick = { onUpdate(settings.copy(targetUpdateRateHz = hz)) },
                    label = { Text("$hz Hz") }
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Adaptive Update Mode", color = palette.textPrimary, modifier = Modifier.weight(1f))
            Switch(checked = settings.adaptiveUpdateMode, onCheckedChange = { onUpdate(settings.copy(adaptiveUpdateMode = it)) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Auto Reconnect on LAN Drop", color = palette.textPrimary, modifier = Modifier.weight(1f))
            Switch(checked = settings.autoReconnect, onCheckedChange = { onUpdate(settings.copy(autoReconnect = it)) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Battery-Saving Mode (Reduce Animations & Haptics)", color = palette.textPrimary, modifier = Modifier.weight(1f))
            Switch(checked = settings.batterySavingMode, onCheckedChange = { onUpdate(settings.copy(batterySavingMode = it)) })
        }
    }
}
