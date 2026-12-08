package com.nexus.controller.controller

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.controller.themes.NexusPalette

@Composable
fun LayoutEditorScreen(
    currentStyle: ControllerStyle,
    layout: ControllerLayoutConfig,
    palette: NexusPalette,
    onSelectStyle: (ControllerStyle) -> Unit,
    onUpdate: (ControllerLayoutConfig) -> Unit,
    onBack: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(palette.background).padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back", color = palette.accent) }
            Text("3D Controller Designs & Layout Editor", color = palette.textPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = { onUpdate(ControllerLayoutConfig()) }) { Text("Reset Layout", color = palette.accent) }
        }

        Text("Choose Gaming Controller Design", color = palette.accent, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ControllerStyle.entries.forEach { st ->
                val selected = st == currentStyle
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) palette.glassSurface else palette.surface)
                        .border(if (selected) 2.dp else 1.dp, if (selected) palette.accent else palette.border, RoundedCornerShape(12.dp))
                        .clickable { onSelectStyle(st) }
                        .padding(10.dp)
                ) {
                    Text(st.displayName, color = if (selected) palette.accent else palette.textPrimary, fontWeight = FontWeight.Bold)
                    Text(st.subtitle, color = palette.textMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Left-Handed Mirror Mode", color = palette.textPrimary, modifier = Modifier.weight(1f))
            Switch(checked = layout.leftHanded, onCheckedChange = { onUpdate(layout.copy(leftHanded = it)) })
        }
        Text("Control Opacity: ${(layout.globalAlpha * 100).toInt()}%", color = palette.textPrimary)
        Slider(value = layout.globalAlpha, onValueChange = { onUpdate(layout.copy(globalAlpha = it)) }, valueRange = 0.25f..1.0f)

        Text("Joystick Size Scale: ${(layout.joystickScale * 100).toInt()}%", color = palette.textPrimary)
        Slider(value = layout.joystickScale, onValueChange = { onUpdate(layout.copy(joystickScale = it)) }, valueRange = 0.7f..1.35f)

        Text("Button Size Scale: ${(layout.buttonScale * 100).toInt()}%", color = palette.textPrimary)
        Slider(value = layout.buttonScale, onValueChange = { onUpdate(layout.copy(buttonScale = it)) }, valueRange = 0.75f..1.35f)
    }
}
