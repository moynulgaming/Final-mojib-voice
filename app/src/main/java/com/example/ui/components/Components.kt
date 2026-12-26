package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SentimentSatisfied
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.FormatUtils
import com.example.audio.ImportResult
import com.example.audio.PlaybackState
import com.example.system.AppUpdateInfo
import com.example.ui.theme.CyberBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.FacebookBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.LocalMojibVisualConfig
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.YouTubeRed
import java.io.File

object VoiceIconCatalog {
    val iconNames = listOf(
        "RecordVoiceOver", "GraphicEq", "Mic", "MusicNote",
        "Headphones", "Bolt", "Star", "Favorite",
        "SentimentSatisfied", "Notifications", "VolumeUp", "Folder"
    )

    fun iconFor(name: String?): ImageVector = when (name) {
        "GraphicEq" -> Icons.Filled.GraphicEq
        "Mic" -> Icons.Filled.Mic
        "MusicNote" -> Icons.Filled.MusicNote
        "Headphones" -> Icons.Filled.Headphones
        "Bolt" -> Icons.Filled.Bolt
        "Star" -> Icons.Filled.Star
        "Favorite" -> Icons.Filled.Favorite
        "SentimentSatisfied" -> Icons.Filled.SentimentSatisfied
        "Notifications" -> Icons.Filled.Notifications
        "VolumeUp" -> Icons.AutoMirrored.Filled.VolumeUp
        "VolumeOff" -> Icons.Filled.VolumeOff
        "Folder" -> Icons.Filled.Folder
        else -> Icons.Filled.RecordVoiceOver
    }

    fun colorForKey(key: String?): Color = when (key?.uppercase()) {
        "VIOLET", "PURPLE" -> NeonViolet
        "BLUE" -> CyberBlue
        "EMERALD", "GREEN" -> EmeraldPulse
        else -> ElectricCyan
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    borderColor: Color = GlassBorder,
    accentGlow: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val visual = LocalMojibVisualConfig.current
    val baseColor = GlassSurface.copy(alpha = (visual.glassAlpha * 0.88f).coerceIn(0.45f, 0.96f))
    val border = BorderStroke(
        width = 1.dp,
        brush = if (accentGlow != null) {
            Brush.linearGradient(listOf(accentGlow.copy(alpha = 0.65f), borderColor))
        } else {
            Brush.linearGradient(listOf(borderColor, borderColor.copy(alpha = 0.35f)))
        }
    )

    Surface(
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = baseColor,
        border = border,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun VoiceThumbnail(
    thumbnailPath: String?,
    iconName: String?,
    title: String,
    size: Dp = 52.dp,
    cornerRadius: Dp = 14.dp,
    isPlaying: Boolean = false,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val file = thumbnailPath?.let { File(it) }?.takeIf { it.exists() }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    listOf(primary.copy(alpha = 0.24f), secondary.copy(alpha = 0.20f))
                )
            )
            .border(
                width = if (isPlaying) 2.dp else 1.dp,
                color = if (isPlaying) primary else GlassBorder,
                shape = RoundedCornerShape(cornerRadius)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (file != null) {
            AsyncImage(
                model = file,
                contentDescription = "Thumbnail for $title",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = VoiceIconCatalog.iconFor(iconName),
                contentDescription = "Icon for $title",
                tint = primary,
                modifier = Modifier.size(size * 0.46f)
            )
        }
        if (isPlaying) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.36f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = "Playing",
                    tint = primary,
                    modifier = Modifier.size(size * 0.44f)
                )
            }
        }
    }
}

@Composable
fun BrandLogoImage(
    size: Dp,
    modifier: Modifier = Modifier,
    showGlowBorder: Boolean = true
) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.Black)
            .then(
                if (showGlowBorder) {
                    Modifier.border(
                        width = 2.dp,
                        brush = Brush.linearGradient(listOf(primary, MaterialTheme.colorScheme.tertiary)),
                        shape = CircleShape
                    )
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_brand_logo),
            contentDescription = "Mojib Voice & Brain Checker logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun TelegramCommunityCard(
    onOpenTelegram: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("telegram_community_card"),
        accentGlow = TelegramBlue,
        contentPadding = PaddingValues(16.dp),
        onClick = onOpenTelegram
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(TelegramBlue),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Telegram logo",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Brain Checker Community",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "t.me/Brain_Checker • Updates & voice packs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TelegramBlue.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, TelegramBlue.copy(alpha = 0.5f))
            ) {
                Text(
                    text = "Join",
                    style = MaterialTheme.typography.labelLarge,
                    color = TelegramBlue,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
fun MiniPlayerBar(
    playback: PlaybackState,
    onOpenPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val voice = playback.currentVoice
    AnimatedVisibility(
        visible = voice != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        if (voice != null) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("mini_player_bar"),
                shape = RoundedCornerShape(18.dp),
                accentGlow = if (playback.isPlaying) MaterialTheme.colorScheme.primary else null,
                contentPadding = PaddingValues(0.dp),
                onClick = onOpenPlayer
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VoiceThumbnail(
                            thumbnailPath = voice.thumbnailPath,
                            iconName = voice.iconName,
                            title = voice.title,
                            size = 42.dp,
                            cornerRadius = 11.dp,
                            isPlaying = playback.isPlaying
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = voice.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${voice.format} • ${FormatUtils.formatDuration(playback.positionMs)} / ${FormatUtils.formatDuration(playback.durationMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier.testTag("mini_player_play_pause")
                        ) {
                            Icon(
                                imageVector = if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (playback.isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onStop,
                            modifier = Modifier.testTag("mini_player_stop")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = "Stop playback",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { playback.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.White.copy(alpha = 0.08f)
                    )
                }
            }
        }
    }
}

@Composable
fun ImportSummaryDialog(
    result: ImportResult,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurface,
        title = {
            Text(
                text = result.packName?.let { "Pack Imported: $it" } ?: "Import Complete",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryLine("Voices extracted", result.importedVoices.toString())
                if (result.attachedThumbnails > 0) {
                    SummaryLine("Images linked", result.attachedThumbnails.toString())
                }
                if (result.createdCategories > 0) {
                    SummaryLine("Categories created", result.createdCategories.toString())
                }
                if (result.createdPlaylists > 0) {
                    SummaryLine("Playlists created", result.createdPlaylists.toString())
                }
                result.usedManifestName?.let {
                    SummaryLine("JSON instructions", it)
                }
                if (result.skippedFiles > 0) {
                    SummaryLine("Unsupported skipped", result.skippedFiles.toString())
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun JsonManifestGuideDialog(onDismiss: () -> Unit) {
    val sampleJson = """
{
  "pack_name": "My Voice Pack",
  "categories": [
    { "name": "Alerts", "color": "CYAN" },
    { "name": "Reactions", "color": "VIOLET" }
  ],
  "voices": [
    {
      "file": "audio/hello.mp3",
      "title": "Hello Intro",
      "category": "Alerts",
      "image": "images/hello.png",
      "volume": 1.0,
      "speed": 1.0,
      "favorite": true,
      "playlists": ["Quick Picks"],
      "note": "Opening clip"
    }
  ]
}
    """.trimIndent()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("ZIP Pack & JSON Guide", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close guide")
                }
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Bundle multiple MP3, WAV, OGG, M4A, or AAC files inside a single .zip archive along with optional thumbnail images and a manifest.json file.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "When imported, Mojib Voice unpacks every audio individually, reads the JSON instructions, creates categories/playlists, and links matching images so you can recognize each voice visually.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, GlassBorder)
                ) {
                    Text(
                        text = sampleJson,
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Text(
                    "Tip: Even without a .json file, all audio files in the ZIP will still be unpacked and images sharing the same filename will be linked automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Got it") }
        }
    )
}

@Composable
fun YouTubeSubscribeCard(
    onOpenYouTube: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("youtube_subscribe_card"),
        accentGlow = YouTubeRed,
        contentPadding = PaddingValues(14.dp),
        onClick = onOpenYouTube
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(YouTubeRed),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayCircle,
                    contentDescription = "YouTube channel logo",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Subscribe @brain_checkerBD",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Watch tutorials, updates & new voice packs on YouTube",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = YouTubeRed
            ) {
                Text(
                    text = "Subscribe",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
fun FacebookCommunityCard(
    onOpenFacebook: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("facebook_community_card"),
        accentGlow = FacebookBlue,
        contentPadding = PaddingValues(14.dp),
        onClick = onOpenFacebook
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(FacebookBlue),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Groups,
                    contentDescription = "Facebook community logo",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Facebook Community",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = "Join our Brain Checker Facebook group",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = FacebookBlue.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, FacebookBlue.copy(alpha = 0.6f))
            ) {
                Text(
                    text = "Join",
                    style = MaterialTheme.typography.labelLarge,
                    color = FacebookBlue,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
fun UpdateAvailableBanner(
    info: AppUpdateInfo,
    onOpenUpdate: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("update_available_banner"),
        accentGlow = EmeraldPulse,
        contentPadding = PaddingValues(14.dp),
        onClick = onOpenUpdate
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(EmeraldPulse.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.SystemUpdate,
                    contentDescription = "Update available",
                    tint = EmeraldPulse,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Update v${info.latestVersionName} Available!",
                    style = MaterialTheme.typography.titleMedium,
                    color = EmeraldPulse,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = info.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EmeraldPulse
            ) {
                Text(
                    text = "Update",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
fun UpdateAvailableDialog(
    info: AppUpdateInfo,
    onDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!info.forceUpdate) onDismiss() },
        containerColor = GlassSurface,
        icon = { Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = EmeraldPulse) },
        title = {
            Text("${info.title} (v${info.latestVersionName})", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = info.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Tap Update Now to open the download page in your browser.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldPulse
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDownload,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPulse, contentColor = Color.Black)
            ) {
                Text("Update Now", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            if (!info.forceUpdate) {
                TextButton(onClick = onDismiss) { Text("Later") }
            }
        }
    )
}

@Composable
fun YouTubeSubscribePromptDialog(
    onSubscribe: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurface,
        icon = {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(YouTubeRed),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.PlayCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
            }
        },
        title = {
            Text("Subscribe to Brain Checker!", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Text(
                "Support 𝐦𝐨𝐲𝐧𝐮𝐥 𝐠𝐚𝐦𝐢𝐧𝐠 by subscribing to @brain_checkerBD on YouTube for new voice packs, tutorials, and app updates!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onSubscribe,
                colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed, contentColor = Color.White)
            ) {
                Text("Subscribe", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Maybe Later") }
        }
    )
}

@Composable
fun UpdateServerSetupDialog(
    currentUrl: String,
    onSaveAndCheck: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var urlText by remember(currentUrl) { mutableStateOf(currentUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurface,
        title = { Text("Online Update Server", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Paste the direct HTTPS link to your hosted update.json file (for example, your GitHub raw update.json URL). Whenever you bump latest_version_code on the server, an Update banner automatically appears inside the app!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = urlText,
                    onValueChange = { urlText = it },
                    label = { Text("update.json HTTPS URL") },
                    placeholder = { Text("https://raw.githubusercontent.com/.../update.json") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, GlassBorder)
                ) {
                    Text(
                        text = """
{
  "latest_version_code": 2,
  "latest_version_name": "1.1",
  "update_title": "New Update!",
  "update_notes": "What's new...",
  "download_url": "https://t.me/Brain_Checker",
  "force_update": false
}
                        """.trimIndent(),
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveAndCheck(urlText) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.Black
                )
            ) {
                Text("Save & Check", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
