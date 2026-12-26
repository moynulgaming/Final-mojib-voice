package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.VoiceItemEntity
import com.example.data.prefs.AppPreferences
import com.example.data.prefs.PopupThemeStyle
import com.example.system.SystemCapabilitySnapshot
import com.example.ui.components.BrandLogoImage
import com.example.ui.components.GlassCard
import com.example.ui.components.VoiceThumbnail
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.StatusWarning

@Composable
fun FloatingPopupSettingsScreen(
    prefs: AppPreferences,
    capabilities: SystemCapabilitySnapshot,
    voices: List<VoiceItemEntity>,
    isOverlayRunning: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onStartOverlay: () -> Unit,
    onStopOverlay: () -> Unit,
    onSetPopupSize: (Float) -> Unit,
    onSetPopupAlpha: (Float) -> Unit,
    onSetPopupTheme: (PopupThemeStyle) -> Unit,
    onSetShowThumbnails: (Boolean) -> Unit,
    onSetAutoHide: (Boolean) -> Unit,
    onSetCollapsedByDefault: (Boolean) -> Unit,
    onPlayPreviewVoice: (VoiceItemEntity) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("floating_popup_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Floating Popup", style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Text(
                "Operate your voice soundboard over other apps with customizable size, transparency & visual thumbnails.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Permission Status Card
        item {
            GlassCard(
                accentGlow = if (capabilities.overlayGranted) EmeraldPulse else StatusWarning
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (capabilities.overlayGranted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (capabilities.overlayGranted) EmeraldPulse else StatusWarning
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (capabilities.overlayGranted) "Overlay Permission Granted" else "Overlay Permission Required",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (capabilities.overlayGranted) "Ready to float above other apps" else "Tap below to allow Display Over Other Apps",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (!capabilities.overlayGranted) {
                        Button(
                            onClick = onRequestOverlayPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("grant_overlay_button")
                        ) {
                            Icon(Icons.Filled.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Grant Overlay")
                        }
                    } else {
                        Button(
                            onClick = if (isOverlayRunning) onStopOverlay else onStartOverlay,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isOverlayRunning) MaterialTheme.colorScheme.error else primary,
                                contentColor = if (isOverlayRunning) Color.White else Color.Black
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("toggle_overlay_service_button")
                        ) {
                            Icon(
                                if (isOverlayRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isOverlayRunning) "Stop Popup" else "Launch Popup")
                        }
                    }
                    if (!capabilities.notificationGranted) {
                        OutlinedButton(
                            onClick = onRequestNotificationPermission,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Alerts")
                        }
                    }
                }
            }
        }

        // Live In-App Popup Preview
        item {
            Text("Live Preview", style = MaterialTheme.typography.titleLarge, color = Color.White)
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A0D16), RoundedCornerShape(22.dp))
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                val previewBg = when (prefs.popupTheme) {
                    PopupThemeStyle.GLASS_DARK -> Color(0xE60B0F1A)
                    PopupThemeStyle.CYBER_BORDER -> Color(0xF005070E)
                    PopupThemeStyle.MINIMAL_SOFT -> Color(0xF2141720)
                }
                val previewBorder = if (prefs.popupTheme == PopupThemeStyle.CYBER_BORDER) primary else GlassBorder
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = previewBg,
                    border = BorderStroke(1.dp, previewBorder),
                    modifier = Modifier
                        .width(prefs.popupSizeDp.dp.coerceAtMost(320.dp))
                        .alpha(prefs.popupAlpha)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BrandLogoImage(size = 24.dp, showGlowBorder = false)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mojib Voice", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("–  ✕", style = MaterialTheme.typography.labelMedium, color = primary)
                        }
                        val previewItems = voices.take(6)
                        if (previewItems.isEmpty()) {
                            Text(
                                "Your imported voices & thumbnails will appear here in a compact rounded-square grid for one-tap playback.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            previewItems.chunked(3).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowItems.forEach { v ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color.White.copy(alpha = 0.08f),
                                            onClick = { onPlayPreviewVoice(v) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier.padding(6.dp)
                                            ) {
                                                if (prefs.popupShowThumbnails) {
                                                    VoiceThumbnail(v.thumbnailPath, v.iconName, v.title, size = 48.dp, cornerRadius = 10.dp)
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                }
                                                Text(
                                                    v.title,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Customization Sliders & Theme
        item {
            GlassCard {
                Text("Popup Size (${prefs.popupSizeDp.toInt()} dp)", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = prefs.popupSizeDp,
                    onValueChange = onSetPopupSize,
                    valueRange = 210f..340f,
                    colors = SliderDefaults.colors(thumbColor = primary, activeTrackColor = primary)
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text("Transparency (${(prefs.popupAlpha * 100).toInt()}%)", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = prefs.popupAlpha,
                    onValueChange = onSetPopupAlpha,
                    valueRange = 0.45f..1.0f,
                    colors = SliderDefaults.colors(thumbColor = primary, activeTrackColor = primary)
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text("Popup Style", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PopupThemeStyle.entries) { style ->
                        FilterChip(
                            selected = prefs.popupTheme == style,
                            onClick = { onSetPopupTheme(style) },
                            label = { Text(style.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = primary.copy(alpha = 0.24f),
                                selectedLabelColor = primary
                            )
                        )
                    }
                }
            }
        }

        // Behavior Toggles
        item {
            GlassCard {
                SettingSwitchRow(
                    title = "Show Voice Thumbnails",
                    subtitle = "Display custom voice images inside the floating panel",
                    checked = prefs.popupShowThumbnails,
                    onCheckedChange = onSetShowThumbnails
                )
                SettingSwitchRow(
                    title = "Auto-hide After Play",
                    subtitle = "Collapse panel back to the floating logo after tapping a voice",
                    checked = prefs.popupAutoHideAfterPlay,
                    onCheckedChange = onSetAutoHide
                )
                SettingSwitchRow(
                    title = "Start Collapsed",
                    subtitle = "Open as a compact draggable bubble first",
                    checked = prefs.popupCollapsedByDefault,
                    onCheckedChange = onSetCollapsedByDefault
                )
            }
        }
    }
}

@Composable
fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
