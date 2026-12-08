package com.nexus.controller.themes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun ThemeSelectorScreen(
    currentTheme: NexusThemeId,
    customAccentArgb: Long,
    palette: NexusPalette,
    onSelectTheme: (NexusThemeId, Long) -> Unit,
    onBack: () -> Unit
) {
    val customPresets = listOf(0xFFFFB300L, 0xFFFF6D00L, 0xFF00BFA5L, 0xFFF50057L, 0xFF651FFFL)
    Column(
        modifier = Modifier.fillMaxSize().background(palette.background).padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back", color = palette.accent) }
            Spacer(Modifier.width(8.dp))
            Text("NEXUS Themes", style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(180.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(NexusThemeId.entries) { themeId ->
                val p = NexusThemes.getPalette(themeId, customAccentArgb)
                val selected = themeId == currentTheme
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.surface)
                        .border(if (selected) 2.dp else 1.dp, if (selected) p.accent else p.border, RoundedCornerShape(14.dp))
                        .clickable { onSelectTheme(themeId, customAccentArgb) }
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(22.dp).clip(CircleShape).background(p.accent))
                        Spacer(Modifier.width(10.dp))
                        Text(p.name, color = p.textPrimary, fontWeight = FontWeight.SemiBold)
                    }
                    if (themeId == NexusThemeId.CUSTOM) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            customPresets.forEach { argb ->
                                Box(
                                    Modifier.size(20.dp).clip(CircleShape).background(Color(argb))
                                        .clickable { onSelectTheme(NexusThemeId.CUSTOM, argb) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
