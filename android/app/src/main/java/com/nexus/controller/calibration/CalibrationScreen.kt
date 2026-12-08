package com.nexus.controller.calibration

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.controller.controller.*
import com.nexus.controller.themes.NexusPalette

@Composable
fun CalibrationScreen(
    leftStick: StickConfig,
    rightStick: StickConfig,
    palette: NexusPalette,
    onSave: (StickConfig, StickConfig) -> Unit,
    onBack: () -> Unit
) {
    var editingLeft by remember { mutableStateOf(true) }
    var left by remember { mutableStateOf(leftStick) }
    var right by remember { mutableStateOf(rightStick) }
    var liveX by remember { mutableFloatStateOf(0f) }
    var liveY by remember { mutableFloatStateOf(0f) }

    val active = if (editingLeft) left else right
    fun updateActive(cfg: StickConfig) {
        if (editingLeft) left = cfg else right = cfg
        onSave(left, right)
    }

    Row(Modifier.fillMaxSize().background(palette.background).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(Modifier.width(220.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            TextButton(onClick = onBack, modifier = Modifier.align(Alignment.Start)) { Text("Back", color = palette.accent) }
            Text("Live Calibration", color = palette.textPrimary, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            AnalogThumbstick(size = 150.dp, palette = palette, stickConfig = active) { x, y -> liveX = x; liveY = y }
            Spacer(Modifier.height(10.dp))
            Text("X: ${"%.3f".format(liveX)} | Y: ${"%.3f".format(liveY)}", color = palette.accent, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = editingLeft, onClick = { editingLeft = true }, label = { Text("Left Stick") })
                FilterChip(selected = !editingLeft, onClick = { editingLeft = false }, label = { Text("Right Stick") })
            }
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text("Sensitivity: ${active.sensitivityPercent.toInt()}%", color = palette.textPrimary)
            Slider(value = active.sensitivityPercent, onValueChange = { updateActive(active.copy(sensitivityPercent = it)) }, valueRange = 1f..200f)

            Text("Inner Deadzone: ${(active.innerDeadzone * 100).toInt()}%", color = palette.textPrimary)
            Slider(value = active.innerDeadzone, onValueChange = { updateActive(active.copy(innerDeadzone = it)) }, valueRange = 0f..0.5f)

            Text("Outer Deadzone: ${(active.outerDeadzone * 100).toInt()}%", color = palette.textPrimary)
            Slider(value = active.outerDeadzone, onValueChange = { updateActive(active.copy(outerDeadzone = it)) }, valueRange = 0.55f..1.0f)

            Text("Response Curve", color = palette.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ResponseCurve.entries.forEach { curve ->
                    FilterChip(
                        selected = active.curve == curve,
                        onClick = { updateActive(active.copy(curve = curve)) },
                        label = { Text(curve.name) }
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Invert Y Axis", color = palette.textPrimary, modifier = Modifier.weight(1f))
                Switch(checked = active.invertY, onCheckedChange = { updateActive(active.copy(invertY = it)) })
            }
        }
    }
}
