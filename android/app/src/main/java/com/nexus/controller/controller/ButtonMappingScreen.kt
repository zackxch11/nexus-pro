package com.nexus.controller.controller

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
fun ButtonMappingScreen(
    mapping: ButtonMappingConfig,
    palette: NexusPalette,
    onUpdate: (ButtonMappingConfig) -> Unit,
    onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(palette.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back", color = palette.accent) }
            Text("Button Mapping Editor", color = palette.textPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = { onUpdate(ButtonMappingConfig()) }) { Text("Restore Defaults", color = palette.accent) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Swap A / B (Nintendo Style)", color = palette.textPrimary, modifier = Modifier.weight(1f))
            Switch(checked = mapping.swapAB, onCheckedChange = { onUpdate(mapping.copy(swapAB = it)) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Swap X / Y", color = palette.textPrimary, modifier = Modifier.weight(1f))
            Switch(checked = mapping.swapXY, onCheckedChange = { onUpdate(mapping.copy(swapXY = it)) })
        }
    }
}
