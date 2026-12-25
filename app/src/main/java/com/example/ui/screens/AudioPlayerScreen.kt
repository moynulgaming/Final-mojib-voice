package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.FormatUtils
import com.example.audio.PlaybackState
import com.example.data.local.VoiceItemEntity
import com.example.ui.components.GlassCard
import com.example.ui.components.VoiceThumbnail
import com.example.ui.theme.FavoriteGold
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun AudioPlayerScreen(
    playback: PlaybackState,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onSetVolume: (Float) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onToggleFavorite: (VoiceItemEntity) -> Unit,
    onAttachImage: (Long) -> Unit
) {
    val voice = playback.currentVoice
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(primary.copy(alpha = 0.14f), Color.Black, Color.Black)
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag("audio_player_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("player_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Now Playing", style = MaterialTheme.typography.titleLarge, color = Color.White)
            if (voice != null) {
                IconButton(onClick = { onAttachImage(voice.id) }, modifier = Modifier.testTag("player_attach_image_button")) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Change voice image", tint = primary)
                }
            } else {
                Spacer(modifier = Modifier.size(48.dp))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (voice == null) {
            GlassCard(shape = RoundedCornerShape(24.dp)) {
                Text(
                    "Select a voice from your library to begin playback.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            return@Column
        }

        // Large Thumbnail Artwork
        VoiceThumbnail(
            thumbnailPath = voice.thumbnailPath,
            iconName = voice.iconName,
            title = voice.title,
            size = 216.dp,
            cornerRadius = 32.dp,
            isPlaying = playback.isPlaying
        )

        Spacer(modifier = Modifier.height(22.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = voice.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${voice.format} • ${FormatUtils.formatFileSize(voice.fileSizeBytes)}" +
                        (voice.sourcePackName?.let { " • $it" } ?: ""),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { onToggleFavorite(voice) }) {
                Icon(
                    imageVector = if (voice.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (voice.isFavorite) FavoriteGold else Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Animated Waveform Visualizer
        WaveformVisualizer(
            isPlaying = playback.isPlaying,
            progress = playback.progress,
            primary = primary,
            secondary = secondary,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Seek Scrubber
        Slider(
            value = playback.positionMs.toFloat(),
            onValueChange = { onSeek(it.toLong()) },
            valueRange = 0f..playback.durationMs.coerceAtLeast(1L).toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = primary,
                activeTrackColor = primary,
                inactiveTrackColor = Color.White.copy(alpha = 0.14f)
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(FormatUtils.formatDuration(playback.positionMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(FormatUtils.formatDuration(playback.durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Transport Controls
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(30.dp))
            }
            FilledIconButton(
                onClick = onTogglePlayPause,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .size(72.dp)
                    .testTag("player_play_pause_button")
            ) {
                Icon(
                    imageVector = if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (playback.isPlaying) "Pause" else "Play",
                    modifier = Modifier.size(38.dp)
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(30.dp))
            }
            IconButton(
                onClick = onStop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
            ) {
                Icon(Icons.Filled.Stop, contentDescription = "Stop", tint = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Per-voice Volume & Speed
        GlassCard(contentPadding = PaddingValues(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = primary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Voice Volume", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text("${(playback.volume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = primary)
            }
            Slider(
                value = playback.volume,
                onValueChange = onSetVolume,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(thumbColor = primary, activeTrackColor = primary)
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text("Playback Speed", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(speeds) { spd ->
                    val selected = abs(playback.speed - spd) < 0.05f
                    FilterChip(
                        selected = selected,
                        onClick = { onSetSpeed(spd) },
                        label = { Text("${spd}x") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = primary.copy(alpha = 0.24f),
                            selectedLabelColor = primary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Timer, contentDescription = null, tint = secondary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sleep Timer", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                if (playback.sleepTimerRemainingMs > 0L) {
                    Text(
                        FormatUtils.formatDuration(playback.sleepTimerRemainingMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = secondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(0 to "Off", 5 to "5m", 15 to "15m", 30 to "30m", 60 to "60m")) { (mins, label) ->
                    val active = mins == 0 && playback.sleepTimerRemainingMs == 0L
                    FilterChip(
                        selected = active,
                        onClick = { onSetSleepTimer(mins) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = secondary.copy(alpha = 0.24f),
                            selectedLabelColor = secondary
                        )
                    )
                }
            }
        }

        playback.errorMessage?.let { err ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun WaveformVisualizer(
    isPlaying: Boolean,
    progress: Float,
    primary: Color,
    secondary: Color,
    modifier: Modifier = Modifier
) {
    val phase by rememberInfiniteTransition(label = "wave").animateFloat(
        initialValue = 0f,
        targetValue = 6.2831855f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    Canvas(modifier = modifier) {
        val barCount = 34
        val gap = size.width / barCount
        val barWidth = gap * 0.52f
        val midY = size.height / 2f

        for (i in 0 until barCount) {
            val ratio = i.toFloat() / barCount.toFloat()
            val amp = if (isPlaying) {
                (0.28f + 0.65f * abs(sin(phase + i * 0.55f))).coerceIn(0.2f, 0.95f)
            } else {
                (0.22f + 0.36f * abs(sin(i * 0.72f)))
            }
            val barHeight = size.height * amp
            val x = i * gap + (gap - barWidth) / 2f
            val y = midY - barHeight / 2f
            val color = if (ratio <= progress) primary else secondary.copy(alpha = 0.25f)
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
