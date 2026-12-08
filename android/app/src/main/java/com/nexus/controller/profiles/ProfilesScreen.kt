package com.nexus.controller.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.controller.themes.NexusPalette

@Composable
fun ProfilesScreen(
    profiles: List<ControllerProfile>,
    activeId: String,
    palette: NexusPalette,
    onSelect: (ControllerProfile) -> Unit,
    onDuplicate: (ControllerProfile) -> Unit,
    onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(palette.background).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back", color = palette.accent) }
            Text("Controller Profiles", color = palette.textPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(profiles) { profile ->
                val selected = profile.id == activeId
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (selected) palette.glassSurface else palette.surface),
                    modifier = Modifier.fillMaxWidth().clickable { onSelect(profile) }
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(profile.name, color = if (selected) palette.accent else palette.textPrimary, fontWeight = FontWeight.Bold)
                            Text("L-Curve: ${profile.leftStick.curve.name} | R-Curve: ${profile.rightStick.curve.name}", color = palette.textMuted, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { onDuplicate(profile) }) { Text("Duplicate", color = palette.accent) }
                    }
                }
            }
        }
    }
}
