package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.FormatUtils
import com.example.audio.PlaybackState
import com.example.data.local.VoiceCategoryEntity
import com.example.data.local.VoiceItemEntity
import com.example.data.local.VoiceProfileEntity
import com.example.ui.components.BrandLogoImage
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelegramCommunityCard
import com.example.ui.components.VoiceThumbnail
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.FavoriteGold
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.NeonViolet

@Composable
fun HomeScreen(
    profiles: List<VoiceProfileEntity>,
    activeProfileId: Long,
    voices: List<VoiceItemEntity>,
    categories: List<VoiceCategoryEntity>,
    favorites: List<VoiceItemEntity>,
    recentlyPlayed: List<VoiceItemEntity>,
    playback: PlaybackState,
    isOverlayRunning: Boolean,
    onSwitchProfile: (Long) -> Unit,
    onImportAudio: () -> Unit,
    onImportZipPack: () -> Unit,
    onShowJsonGuide: () -> Unit,
    onToggleOverlay: () -> Unit,
    onPlayVoice: (VoiceItemEntity) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenTelegram: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val activeProfile = profiles.firstOrNull { it.id == activeProfileId }
    var showProfileMenu by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Brand Hero Header
        item {
            GlassCard(
                accentGlow = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BrandLogoImage(
                        size = 58.dp,
                        modifier = Modifier.clickable(onClick = onOpenAbout)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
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
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    Icons.Filled.SwapHoriz,
                                    contentDescription = "Switch profile",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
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
                }

                Spacer(modifier = Modifier.height(16.dp))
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

        // Quick Actions (Import Audio + ZIP Pack with JSON + Floating Popup)
        item {
            SectionHeader(title = "Quick Actions")
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Filled.FolderZip,
                    title = "ZIP Pack",
                    subtitle = "JSON + Audio + Img",
                    accent = MaterialTheme.colorScheme.primary,
                    onClick = onImportZipPack,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_import_zip_button")
                )
                QuickActionTile(
                    icon = Icons.Filled.AudioFile,
                    title = "Add Audio",
                    subtitle = "MP3, WAV, OGG+",
                    accent = NeonViolet,
                    onClick = onImportAudio,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_import_audio_button")
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Filled.PictureInPictureAlt,
                    title = if (isOverlayRunning) "Popup Active" else "Start Popup",
                    subtitle = "Floating Soundboard",
                    accent = if (isOverlayRunning) EmeraldPulse else MaterialTheme.colorScheme.tertiary,
                    onClick = onToggleOverlay,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_toggle_popup_button")
                )
                QuickActionTile(
                    icon = Icons.Filled.HelpOutline,
                    title = "JSON Guide",
                    subtitle = "Pack Instructions",
                    accent = MaterialTheme.colorScheme.secondary,
                    onClick = onShowJsonGuide,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_json_guide_button")
                )
            }
        }

        // Recently Played Rail
        if (recentlyPlayed.isNotEmpty()) {
            item {
                SectionHeader(title = "Recently Played", actionLabel = "Library", onAction = onOpenLibrary)
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recentlyPlayed, key = { it.id }) { voice ->
                        val isPlaying = playback.currentVoice?.id == voice.id && playback.isPlaying
                        GlassCard(
                            modifier = Modifier.width(128.dp),
                            shape = RoundedCornerShape(18.dp),
                            accentGlow = if (isPlaying) MaterialTheme.colorScheme.primary else null,
                            contentPadding = PaddingValues(10.dp),
                            onClick = { onPlayVoice(voice) }
                        ) {
                            VoiceThumbnail(
                                thumbnailPath = voice.thumbnailPath,
                                iconName = voice.iconName,
                                title = voice.title,
                                size = 108.dp,
                                cornerRadius = 12.dp,
                                isPlaying = isPlaying,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = voice.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${voice.format} • ${FormatUtils.formatDuration(voice.durationMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Favorites Quick Access
        item {
            SectionHeader(title = "Favorite Shortcuts", actionLabel = "View All", onAction = onOpenLibrary)
            Spacer(modifier = Modifier.height(10.dp))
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
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (voices.isEmpty()) "Your voice hub is ready" else "No favorites pinned yet",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (voices.isEmpty()) "Import a ZIP voice pack with JSON metadata or individual audio files." else "Tap the heart icon on any voice to pin it here for one-tap playback.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    favorites.take(5).forEach { voice ->
                        val isPlaying = playback.currentVoice?.id == voice.id && playback.isPlaying
                        GlassCard(
                            shape = RoundedCornerShape(18.dp),
                            accentGlow = if (isPlaying) MaterialTheme.colorScheme.primary else null,
                            contentPadding = PaddingValues(10.dp),
                            onClick = { onPlayVoice(voice) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                VoiceThumbnail(
                                    thumbnailPath = voice.thumbnailPath,
                                    iconName = voice.iconName,
                                    title = voice.title,
                                    size = 50.dp,
                                    cornerRadius = 12.dp,
                                    isPlaying = isPlaying
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = voice.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${voice.format} • ${FormatUtils.formatFileSize(voice.fileSizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onPlayVoice(voice) }) {
                                    Icon(
                                        Icons.Filled.PlayArrow,
                                        contentDescription = "Play ${voice.title}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Popup Shortcut Banner
        item {
            GlassCard(
                onClick = onOpenOverlaySettings,
                accentGlow = if (isOverlayRunning) EmeraldPulse else null
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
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
                        Text("Floating Popup Controls", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (isOverlayRunning) "Running over other apps • Tap to customize" else "Customize bubble size, transparency & theme",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Telegram Community Card
        item {
            TelegramCommunityCard(onOpenTelegram = onOpenTelegram)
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
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        accentGlow = accent,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.linearGradient(
                        listOf(accent.copy(alpha = 0.25f), accent.copy(alpha = 0.08f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1)
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
