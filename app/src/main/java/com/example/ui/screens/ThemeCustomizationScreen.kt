package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.prefs.AccentTheme
import com.example.data.prefs.AppPreferences
import com.example.ui.components.GlassCard
import com.example.ui.theme.CyberBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.NeonViolet

@Composable
fun ThemeCustomizationScreen(
    prefs: AppPreferences,
    onBack: () -> Unit,
    onSetAccentTheme: (AccentTheme) -> Unit,
    onSetAmoledPureBlack: (Boolean) -> Unit,
    onSetGlassIntensity: (Float) -> Unit
) {
    val swatches = listOf(
        AccentTheme.ELECTRIC_CYAN to ElectricCyan,
        AccentTheme.NEON_VIOLET to NeonViolet,
        AccentTheme.CYBER_BLUE to CyberBlue,
        AccentTheme.EMERALD_PULSE to EmeraldPulse
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("theme_customization_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text("Theme & Visuals", style = MaterialTheme.typography.headlineMedium, color = Color.White)
            }
        }

        // Live Preview Banner
        item {
            GlassCard(
                accentGlow = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(24.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Palette, contentDescription = null, tint = Color.Black)
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(prefs.accentTheme.label, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(
                            if (prefs.amoledPureBlack) "Pure #000000 AMOLED canvas" else "Deep Obsidian canvas",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            GlassCard {
                Text("Accent Color Palette", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    swatches.forEach { (theme, color) ->
                        val selected = prefs.accentTheme == theme
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) color.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.04f),
                            border = BorderStroke(1.dp, if (selected) color else Color.White.copy(alpha = 0.08f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSetAccentTheme(theme) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(color),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(theme.label, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                SettingSwitchRow(
                    title = "Pure AMOLED Black",
                    subtitle = "Use true #000000 background for maximum OLED contrast & battery savings",
                    checked = prefs.amoledPureBlack,
                    onCheckedChange = onSetAmoledPureBlack
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    "Glass Surface Opacity (${(prefs.glassIntensity * 100).toInt()}%)",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White
                )
                Slider(
                    value = prefs.glassIntensity,
                    onValueChange = onSetGlassIntensity,
                    valueRange = 0.35f..1.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }
    }
}
