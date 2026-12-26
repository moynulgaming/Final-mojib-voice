package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.audio.FormatUtils
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.VoiceProfileEntity
import com.example.data.prefs.AppPreferences
import com.example.data.repo.StorageStats
import com.example.system.UpdateCheckState
import com.example.ui.components.FacebookCommunityCard
import com.example.ui.components.GlassCard
import com.example.ui.components.TelegramCommunityCard
import com.example.ui.components.YouTubeSubscribeCard
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.StatusError
import androidx.compose.material.icons.filled.SystemUpdate

@Composable
fun AppSettingsScreen(
    prefs: AppPreferences,
    profiles: List<VoiceProfileEntity>,
    history: List<PlaybackHistoryEntity>,
    storageStats: StorageStats,
    updateState: UpdateCheckState,
    onSwitchProfile: (Long) -> Unit,
    onCreateProfile: (String, String, String) -> Unit,
    onDeleteProfile: (VoiceProfileEntity) -> Unit,
    onExportZip: () -> Unit,
    onImportZip: () -> Unit,
    onShowJsonGuide: () -> Unit,
    onCleanStorage: () -> Unit,
    onClearHistory: () -> Unit,
    onSetGlobalVolume: (Float) -> Unit,
    onSetRepeatEnabled: (Boolean) -> Unit,
    onSetAutoPlayNext: (Boolean) -> Unit,
    onSetRememberLastPlayed: (Boolean) -> Unit,
    onSetLowRamMode: (Boolean) -> Unit,
    onSetBatteryFriendlyService: (Boolean) -> Unit,
    onSetAutoCheckUpdates: (Boolean) -> Unit,
    onCheckUpdatesNow: () -> Unit,
    onOpenUpdateServerSetup: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenCompatibility: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenYouTube: () -> Unit,
    onOpenFacebook: () -> Unit,
    onOpenTelegram: () -> Unit
) {
    var showCreateProfileDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("app_settings_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, color = Color.White)
        }

        // Custom Profiles (NO Free Fire / PUBG / BGMI presets)
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Custom Profiles", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(
                            "Organize separate libraries & categories",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { showCreateProfileDialog = true }, modifier = Modifier.testTag("create_profile_button")) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    profiles.forEach { profile ->
                        val active = profile.id == prefs.activeProfileId
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSwitchProfile(profile.id) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.name + if (active) " (Active)" else "",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) MaterialTheme.colorScheme.primary else Color.White
                                    )
                                    if (profile.description.isNotBlank()) {
                                        Text(
                                            profile.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (profiles.size > 1) {
                                    IconButton(onClick = { onDeleteProfile(profile) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete profile", tint = StatusError)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Backup & Restore ZIP Pack
        item {
            GlassCard {
                Text("Backup & Voice Packs", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.height(6.dp))
                SettingsNavRow(
                    icon = Icons.Filled.Archive,
                    title = "Export Library (ZIP + JSON)",
                    subtitle = "Save audios, thumbnails & manifest.json",
                    onClick = onExportZip
                )
                SettingsNavRow(
                    icon = Icons.Filled.FolderZip,
                    title = "Restore / Import Pack (ZIP)",
                    subtitle = "Unpack audio files & JSON instructions",
                    onClick = onImportZip
                )
                SettingsNavRow(
                    icon = Icons.Filled.HelpOutline,
                    title = "JSON Pack Format Guide",
                    subtitle = "See supported keys for voice metadata",
                    onClick = onShowJsonGuide
                )
            }
        }

        // Playback & Optimization
        item {
            GlassCard {
                Text("Audio & Performance", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Master Volume (${(prefs.globalVolume * 100).toInt()}%)",
                    style = MaterialTheme.typography.titleSmall
                )
                Slider(
                    value = prefs.globalVolume,
                    onValueChange = onSetGlobalVolume,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
                SettingSwitchRow(
                    title = "Repeat Current Track",
                    subtitle = "Off by default — audio plays once unless enabled",
                    checked = prefs.repeatEnabled,
                    onCheckedChange = onSetRepeatEnabled
                )
                SettingSwitchRow(
                    title = "Auto-Play Next in Queue",
                    subtitle = "Off by default — prevents automatic replay/chaining",
                    checked = prefs.autoPlayNext,
                    onCheckedChange = onSetAutoPlayNext
                )
                SettingSwitchRow(
                    title = "Remember Last Played",
                    subtitle = "Restore your previous voice in the mini player without auto-playing",
                    checked = prefs.rememberLastPlayed,
                    onCheckedChange = onSetRememberLastPlayed
                )
                SettingSwitchRow(
                    title = "Low RAM Mode",
                    subtitle = "Reduce thumbnail cache footprint on low-memory devices",
                    checked = prefs.lowRamMode,
                    onCheckedChange = onSetLowRamMode
                )
                SettingSwitchRow(
                    title = "Battery-Friendly Service",
                    subtitle = "Keep background playback lightweight while idle",
                    checked = prefs.batteryFriendlyService,
                    onCheckedChange = onSetBatteryFriendlyService
                )
            }
        }

        // Storage Monitor & History
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Storage Usage", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(
                            "Total: ${FormatUtils.formatFileSize(storageStats.totalBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    TextButton(onClick = onCleanStorage) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clean")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Audio: ${FormatUtils.formatFileSize(storageStats.audioBytes)} (${storageStats.audioFileCount})  •  Images: ${FormatUtils.formatFileSize(storageStats.thumbnailBytes)} (${storageStats.thumbnailFileCount})  •  Cache: ${FormatUtils.formatFileSize(storageStats.cacheBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingsNavRow(
                    icon = Icons.Filled.History,
                    title = "Playback History",
                    subtitle = "${history.size} recent play event(s)",
                    onClick = { showHistoryDialog = true }
                )
            }
        }

        // Online App Update Server
        item {
            val statusText = when (updateState) {
                is UpdateCheckState.Checking -> "Checking online server..."
                is UpdateCheckState.UpdateAvailable -> "Update v${updateState.info.latestVersionName} available!"
                is UpdateCheckState.UpToDate -> "Up to date (v${BuildConfig.VERSION_NAME})"
                is UpdateCheckState.NoServerConfigured -> "Server URL not set yet"
                is UpdateCheckState.Error -> updateState.message
                UpdateCheckState.Idle -> if (prefs.updateServerUrl.isBlank()) "Server URL not set yet" else "Installed: v${BuildConfig.VERSION_NAME}"
            }
            GlassCard(
                accentGlow = if (updateState is UpdateCheckState.UpdateAvailable) EmeraldPulse else MaterialTheme.colorScheme.primary
            ) {
                Text("Online Update Server", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.height(6.dp))
                SettingsNavRow(
                    icon = Icons.Filled.SystemUpdate,
                    title = "Update Server URL",
                    subtitle = statusText,
                    onClick = onOpenUpdateServerSetup
                )
                SettingSwitchRow(
                    title = "Auto-Check Updates",
                    subtitle = "Show an Update banner automatically when you publish a new version",
                    checked = prefs.autoCheckUpdates,
                    onCheckedChange = onSetAutoCheckUpdates
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onCheckUpdatesNow) {
                        Text("Check Now")
                    }
                    TextButton(onClick = onOpenUpdateServerSetup) {
                        Text("Configure Server")
                    }
                }
            }
        }

        // Sub-screens Navigation
        item {
            GlassCard {
                SettingsNavRow(
                    icon = Icons.Filled.Palette,
                    title = "Theme Customization",
                    subtitle = "${prefs.accentTheme.label} • AMOLED Glass",
                    onClick = onOpenTheme
                )
                SettingsNavRow(
                    icon = Icons.Filled.Shield,
                    title = "Root & Shizuku Manager",
                    subtitle = "Compatibility status & safe fallback modes",
                    onClick = onOpenCompatibility
                )
                SettingsNavRow(
                    icon = Icons.Filled.Info,
                    title = "About Developer",
                    subtitle = "𝐦𝐨𝐣𝐢𝐛 𝐯𝐨𝐢𝐜𝐞 • 𝐦𝐨𝐲𝐧𝐮𝐥 𝐠𝐚𝐦𝐢𝐧𝐠",
                    onClick = onOpenAbout
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                YouTubeSubscribeCard(onOpenYouTube = onOpenYouTube)
                FacebookCommunityCard(onOpenFacebook = onOpenFacebook)
                TelegramCommunityCard(onOpenTelegram = onOpenTelegram)
            }
        }
    }

    if (showCreateProfileDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateProfileDialog = false },
            containerColor = GlassSurface,
            title = { Text("New Custom Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Profile Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Description (optional)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        onCreateProfile(name, desc, "GraphicEq")
                        showCreateProfileDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateProfileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            containerColor = GlassSurface,
            title = { Text("Playback History") },
            text = {
                if (history.isEmpty()) {
                    Text("No playback history yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(history, key = { it.id }) { item ->
                            Column {
                                Text(item.voiceTitle, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${item.format} • ${FormatUtils.formatTimestamp(item.playedAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistoryDialog = false }) { Text("Close") }
            },
            dismissButton = {
                if (history.isNotEmpty()) {
                    TextButton(onClick = { onClearHistory(); showHistoryDialog = false }) {
                        Text("Clear", color = StatusError)
                    }
                }
            }
        )
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
