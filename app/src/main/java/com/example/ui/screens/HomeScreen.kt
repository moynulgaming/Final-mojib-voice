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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.AudioOutputMode
import com.example.audio.PlaybackState
import com.example.audio.TransmissionState
import com.example.data.local.VoiceCategoryEntity
import com.example.data.local.VoiceItemEntity
import com.example.data.local.VoiceProfileEntity
import com.example.system.SystemCapabilitySnapshot
import com.example.system.UpdateCheckState
import com.example.ui.components.BrandLogoImage
import com.example.ui.components.FacebookCommunityCard
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelegramCommunityCard
import com.example.ui.components.UpdateAvailableBanner
import com.example.ui.components.VoiceThumbnail
import com.example.ui.components.YouTubeSubscribeCard
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.FavoriteGold
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.StatusWarning

@Composable
fun HomeScreen(
    profiles: List<VoiceProfileEntity>,
    activeProfileId: Long,
    voices: List<VoiceItemEntity>,
    categories: List<VoiceCategoryEntity>,
    favorites: List<VoiceItemEntity>,
    recentlyPlayed: List<VoiceItemEntity>,
    playback: PlaybackState,
    capabilities: SystemCapabilitySnapshot,
    updateState: UpdateCheckState,
    isOverlayRunning: Boolean,
    onSwitchProfile: (Long) -> Unit,
    onImportAudio: () -> Unit,
    onImportZipPack: () -> Unit,
    onShowJsonGuide: () -> Unit,
    onToggleOverlay: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenCompatibility: () -> Unit,
    onPlayVoice: (VoiceItemEntity) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onOpenUpdateServerSetup: () -> Unit,
    onOpenYouTube: () -> Unit,
    onOpenFacebook: () -> Unit,
    onOpenTelegram: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val activeProfile = profiles.firstOrNull { it.id == activeProfileId }
    var showProfileMenu by remember { mutableStateOf(false) }
    var showTopMoreMenu by remember { mutableStateOf(false) }
    val availableUpdate = (updateState as? UpdateCheckState.UpdateAvailable)?.info

    val rootOrShizukuLabel = when {
        capabilities.kernelSuNextInstalled -> "KernelSU Next"
        capabilities.kernelSuInstalled -> "KernelSU"
        capabilities.apatchInstalled -> "APatch"
        capabilities.magiskInstalled || capabilities.suBinaryFound -> "Magisk / Root"
        capabilities.shizukuInstalled -> "Shizuku Ready"
        else -> "Standard Safe"
    }
    val rootOrShizukuActive = capabilities.shizukuInstalled ||
        capabilities.magiskInstalled ||
        capabilities.kernelSuInstalled ||
        capabilities.kernelSuNextInstalled ||
        capabilities.apatchInstalled ||
        capabilities.suBinaryFound

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Update Available Banner (when online server reports a newer version)
        if (availableUpdate != null) {
            item {
                UpdateAvailableBanner(
                    info = availableUpdate,
                    onOpenUpdate = onOpenUpdateDialog
                )
            }
        }

        // Brand Hero Header with Top-Right 3-Dot Menu
        item {
            GlassCard(
                accentGlow = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BrandLogoImage(
                        size = 54.dp,
                        modifier = Modifier.clickable(onClick = onOpenAbout)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "𝐦𝐨𝐣𝐢𝐛 𝐯𝐨𝐢𝐜𝐞",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = "by 𝐦𝐨𝐲𝐧𝐮𝐥 𝐠𝐚𝐦𝐢𝐧𝐠",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Box {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            modifier = Modifier
                                .clickable { showProfileMenu = true }
                                .testTag("profile_switcher_chip")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    Icons.Filled.SwapHoriz,
                                    contentDescription = "Switch profile",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = activeProfile?.name ?: "Default",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showProfileMenu,
                            onDismissRequest = { showProfileMenu = false },
                            containerColor = GlassSurfaceHigh
                        ) {
                            profiles.forEach { profile ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = profile.name,
                                            fontWeight = if (profile.id == activeProfileId) FontWeight.Bold else FontWeight.Normal,
                                            color = if (profile.id == activeProfileId) MaterialTheme.colorScheme.primary else Color.White
                                        )
                                    },
                                    onClick = {
                                        onSwitchProfile(profile.id)
                                        showProfileMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Top-Right 3-Dot Menu
                    Box {
                        IconButton(
                            onClick = { showTopMoreMenu = true },
                            modifier = Modifier.testTag("home_top_more_menu_button")
                        ) {
                            Box {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "Menu",
                                    tint = Color.White
                                )
                                if (availableUpdate != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(EmeraldPulse)
                                            .align(Alignment.TopEnd)
                                    )
                                }
                            }
                        }
                        DropdownMenu(
                            expanded = showTopMoreMenu,
                            onDismissRequest = { showTopMoreMenu = false },
                            containerColor = GlassSurfaceHigh
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (availableUpdate != null) "Update v${availableUpdate.latestVersionName}!" else "Check for Updates",
                                        color = if (availableUpdate != null) EmeraldPulse else Color.White,
                                        fontWeight = if (availableUpdate != null) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = if (availableUpdate != null) EmeraldPulse else MaterialTheme.colorScheme.primary)
                                },
                                onClick = {
                                    showTopMoreMenu = false
                                    if (availableUpdate != null) onOpenUpdateDialog() else onOpenUpdateServerSetup()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Voice Library") },
                                leadingIcon = { Icon(Icons.Filled.LibraryMusic, contentDescription = null) },
                                onClick = { showTopMoreMenu = false; onOpenLibrary() }
                            )
                            DropdownMenuItem(
                                text = { Text("Playlists") },
                                leadingIcon = { Icon(Icons.Filled.QueueMusic, contentDescription = null) },
                                onClick = { showTopMoreMenu = false; onOpenPlaylists() }
                            )
                            DropdownMenuItem(
                                text = { Text("Floating Popup") },
                                leadingIcon = { Icon(Icons.Filled.PictureInPictureAlt, contentDescription = null) },
                                onClick = { showTopMoreMenu = false; onOpenOverlaySettings() }
                            )
                            DropdownMenuItem(
                                text = { Text("Root & Shizuku") },
                                leadingIcon = { Icon(Icons.Filled.Shield, contentDescription = null) },
                                onClick = { showTopMoreMenu = false; onOpenCompatibility() }
                            )
                            DropdownMenuItem(
                                text = { Text("Theme & Visuals") },
                                leadingIcon = { Icon(Icons.Filled.Palette, contentDescription = null) },
                                onClick = { showTopMoreMenu = false; onOpenTheme() }
                            )
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                onClick = { showTopMoreMenu = false; onOpenSettings() }
                            )
                            DropdownMenuItem(
                                text = { Text("About Developer") },
                                leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                                onClick = { showTopMoreMenu = false; onOpenAbout() }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatPill("Voices", voices.size.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    StatPill("Categories", categories.size.toString(), NeonViolet, Modifier.weight(1f))
                    StatPill("Favorites", favorites.size.toString(), FavoriteGold, Modifier.weight(1f))
                }
            }
        }

        // MAIN PERMISSIONS, OVERLAY & ROOT/SHIZUKU HUB ON HOME SCREEN
        item {
            SectionHeader(title = "Overlay & Permissions", actionLabel = "Manage", onAction = onOpenCompatibility)
            Spacer(modifier = Modifier.height(8.dp))
            GlassCard(
                shape = RoundedCornerShape(22.dp),
                accentGlow = if (capabilities.overlayGranted && isOverlayRunning) EmeraldPulse else StatusWarning,
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PermissionSquareTile(
                        icon = Icons.Filled.Layers,
                        title = "Overlay",
                        status = if (capabilities.overlayGranted) {
                            if (isOverlayRunning) "Running" else "Granted"
                        } else "Tap to Allow",
                        isReady = capabilities.overlayGranted,
                        accent = if (isOverlayRunning) EmeraldPulse else MaterialTheme.colorScheme.primary,
                        onClick = if (capabilities.overlayGranted) onToggleOverlay else onRequestOverlayPermission,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_perm_overlay")
                    )
                    PermissionSquareTile(
                        icon = Icons.Filled.Shield,
                        title = "Root / Shizuku",
                        status = rootOrShizukuLabel,
                        isReady = rootOrShizukuActive,
                        accent = if (rootOrShizukuActive) EmeraldPulse else NeonViolet,
                        onClick = onOpenCompatibility,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_perm_root_shizuku")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PermissionSquareTile(
                        icon = Icons.Filled.NotificationsActive,
                        title = "Notifications",
                        status = if (capabilities.notificationGranted) "Allowed" else "Tap to Allow",
                        isReady = capabilities.notificationGranted,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = onRequestNotificationPermission,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_perm_notifications")
                    )
                    PermissionSquareTile(
                        icon = Icons.Filled.BatterySaver,
                        title = "Battery",
                        status = if (capabilities.batteryUnrestricted) "Unrestricted" else "Tap to Fix",
                        isReady = capabilities.batteryUnrestricted,
                        accent = MaterialTheme.colorScheme.tertiary,
                        onClick = onOpenBatterySettings,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_perm_battery")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                playback.transmissionState == TransmissionState.PAUSED_FOR_CALL ->
                                    "Audio paused • Active phone call detected"
                                playback.outputMode == AudioOutputMode.GAME_VOICE_CHAT ->
                                    "Game Voice Chat mode • ${playback.routingReport.shortStatus} (speaker output blocked)"
                                else ->
                                    "${playback.routingReport.shortStatus} • Auto-play OFF"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Quick Actions (Import Audio + ZIP Pack with JSON + Floating Popup)
        item {
            SectionHeader(title = "Quick Actions")
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactActionTile(
                    icon = Icons.Filled.FolderZip,
                    title = "ZIP Pack",
                    accent = MaterialTheme.colorScheme.primary,
                    onClick = onImportZipPack,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_import_zip_button")
                )
                CompactActionTile(
                    icon = Icons.Filled.AudioFile,
                    title = "Add Audio",
                    accent = NeonViolet,
                    onClick = onImportAudio,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_import_audio_button")
                )
                CompactActionTile(
                    icon = Icons.Filled.PictureInPictureAlt,
                    title = if (isOverlayRunning) "Stop Popup" else "Start Popup",
                    accent = if (isOverlayRunning) EmeraldPulse else MaterialTheme.colorScheme.tertiary,
                    onClick = onToggleOverlay,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_toggle_popup_button")
                )
                CompactActionTile(
                    icon = Icons.Filled.HelpOutline,
                    title = "JSON Guide",
                    accent = MaterialTheme.colorScheme.secondary,
                    onClick = onShowJsonGuide,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_json_guide_button")
                )
            }
        }

        // Recently Played Compact Square Rail
        if (recentlyPlayed.isNotEmpty()) {
            item {
                SectionHeader(title = "Recently Played", actionLabel = "Library", onAction = onOpenLibrary)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(recentlyPlayed, key = { it.id }) { voice ->
                        val isPlaying = playback.currentVoice?.id == voice.id && playback.isPlaying
                        CompactVoiceSquareTile(
                            voice = voice,
                            isPlaying = isPlaying,
                            onClick = { onPlayVoice(voice) },
                            modifier = Modifier.width(96.dp)
                        )
                    }
                }
            }
        }

        // Favorites Compact Square Grid (3 per row so many fit on screen!)
        item {
            SectionHeader(title = "Favorite Shortcuts", actionLabel = "View All", onAction = onOpenLibrary)
            Spacer(modifier = Modifier.height(8.dp))
            if (favorites.isEmpty()) {
                GlassCard(onClick = if (voices.isEmpty()) onImportZipPack else onOpenLibrary) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(FavoriteGold.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Favorite, contentDescription = null, tint = FavoriteGold)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (voices.isEmpty()) "Your voice hub is ready" else "No favorites pinned yet",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (voices.isEmpty()) "Import a ZIP voice pack with JSON metadata or individual audio files." else "Tap the heart icon on any voice to pin it here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    favorites.take(9).chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { voice ->
                                val isPlaying = playback.currentVoice?.id == voice.id && playback.isPlaying
                                CompactVoiceSquareTile(
                                    voice = voice,
                                    isPlaying = isPlaying,
                                    onClick = { onPlayVoice(voice) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Popup Settings Shortcut
        item {
            GlassCard(onClick = onOpenOverlaySettings, accentGlow = if (isOverlayRunning) EmeraldPulse else null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.PictureInPictureAlt,
                            contentDescription = null,
                            tint = if (isOverlayRunning) EmeraldPulse else MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Floating Popup Settings", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (isOverlayRunning) "Running • Tap to adjust size & transparency" else "Customize popup grid, size & opacity",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Social Community Cards: YouTube Subscribe + Facebook Group + Telegram
        item {
            SectionHeader(title = "Community & Updates")
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                YouTubeSubscribeCard(onOpenYouTube = onOpenYouTube)
                FacebookCommunityCard(onOpenFacebook = onOpenFacebook)
                TelegramCommunityCard(onOpenTelegram = onOpenTelegram)
            }
        }
    }
}

@Composable
private fun StatPill(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.Black.copy(alpha = 0.36f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = accent, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PermissionSquareTile(
    icon: ImageVector,
    title: String,
    status: String,
    isReady: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeColor = if (isReady) EmeraldPulse else StatusWarning
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (isReady) accent.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.05f),
        border = BorderStroke(1.dp, if (isReady) accent.copy(alpha = 0.5f) else StatusWarning.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Icon(
                    imageVector = if (isReady) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1)
            Text(
                status,
                style = MaterialTheme.typography.labelSmall,
                color = badgeColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactActionTile(
    icon: ImageVector,
    title: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        accentGlow = accent,
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 6.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.08f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactVoiceSquareTile(
    voice: VoiceItemEntity,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        accentGlow = if (isPlaying) MaterialTheme.colorScheme.primary else null,
        contentPadding = PaddingValues(7.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                VoiceThumbnail(
                    thumbnailPath = voice.thumbnailPath,
                    iconName = voice.iconName,
                    title = voice.title,
                    size = 76.dp,
                    cornerRadius = 12.dp,
                    isPlaying = isPlaying
                )
                if (isPlaying) {
                    Box(
                        modifier = Modifier
                            .padding(4.dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = "Stop", tint = Color.Black, modifier = Modifier.size(12.dp))
                    }
                }
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = voice.title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
