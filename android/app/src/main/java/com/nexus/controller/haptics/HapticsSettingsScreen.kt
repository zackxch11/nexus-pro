package com.nexus.controller.haptics

import androidx.compose.foundation.background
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
fun HapticsSettingsScreen(
    config: HapticsConfig,
    engine: NexusHapticEngine,
    palette: NexusPalette,
    onUpdate: (HapticsConfig) -> Unit,
    onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(palette.background).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back", color = palette.accent) }
            Text("Haptic Feedback Studio", style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { engine.testPulse(config) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
            ) { Text("Test Haptics", color = palette.background, fontWeight = FontWeight.Bold) }
        }
        Text(
            "Hardware: ${if (engine.hasVibrator) "Vibrator Ready" else "No Vibrator"} | Amplitude Control: ${if (engine.hasAmplitudeControl) "Supported" else "Fixed"}",
            color = palette.textMuted,
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(10.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Master Haptics", color = palette.textPrimary, modifier = Modifier.weight(1f))
                    Switch(checked = config.masterEnabled, onCheckedChange = { onUpdate(config.copy(masterEnabled = it)) })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Battery-Saving Haptics", color = palette.textPrimary, modifier = Modifier.weight(1f))
                    Switch(checked = config.batterySavingMode, onCheckedChange = { onUpdate(config.copy(batterySavingMode = it)) })
                }
                Text("Global Intensity: ${config.globalIntensityPercent}%", color = palette.textPrimary)
                Slider(
                    value = config.globalIntensityPercent.toFloat(),
                    onValueChange = { onUpdate(config.copy(globalIntensityPercent = it.toInt(), preset = HapticPreset.CUSTOM)) },
                    valueRange = 0f..100f
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HapticPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = config.preset == preset,
                            onClick = { onUpdate(HapticsConfig.forPreset(preset)) },
                            label = { Text(preset.name) }
                        )
                    }
                }
            }

            items(HapticControlEvent.entries) { event ->
                val tuning = config.effects[event] ?: EffectTuning()
                Card(colors = CardDefaults.cardColors(containerColor = palette.surface)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(event.name.replace('_', ' '), color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                            Text("${tuning.durationMs}ms | ${tuning.intensityPercent}% | ${tuning.pattern.name}", color = palette.textMuted, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { engine.trigger(event, config) }) { Text("Test", color = palette.accent) }
                        Switch(
                            checked = tuning.enabled,
                            onCheckedChange = { enabled ->
                                val map = config.effects.toMutableMap()
                                map[event] = tuning.copy(enabled = enabled)
                                onUpdate(config.copy(effects = map, preset = HapticPreset.CUSTOM))
                            }
                        )
                    }
                }
            }
        }
    }
}
