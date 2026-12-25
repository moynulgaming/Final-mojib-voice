package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.FormatUtils
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistEntryEntity
import com.example.data.local.VoiceItemEntity
import com.example.ui.components.GlassCard
import com.example.ui.components.VoiceThumbnail
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.StatusError

@Composable
fun PlaylistManagerScreen(
    playlists: List<PlaylistEntity>,
    entries: List<PlaylistEntryEntity>,
    voices: List<VoiceItemEntity>,
    onCreatePlaylist: (String, String) -> Unit,
    onRenamePlaylist: (PlaylistEntity, String, String) -> Unit,
    onDeletePlaylist: (PlaylistEntity) -> Unit,
    onPlayPlaylist: (Long) -> Unit,
    onPlayVoice: (VoiceItemEntity, List<VoiceItemEntity>) -> Unit,
    onAddVoiceToPlaylist: (Long, Long) -> Unit,
    onRemoveVoiceFromPlaylist: (Long, Long) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var expandedId by remember { mutableStateOf<Long?>(null) }
    var addTrackPlaylistId by remember { mutableStateOf<Long?>(null) }

    val voiceById = remember(voices) { voices.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("playlist_manager_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Playlists", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    Text(
                        "${playlists.size} custom queue(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showCreateDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("create_playlist_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New")
                }
            }
        }

        if (playlists.isEmpty()) {
            item {
                GlassCard(shape = RoundedCornerShape(24.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.QueueMusic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text("No playlists yet", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Create custom voice queues for quick sequential playback, or import a ZIP voice pack with playlists defined in its .json manifest.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(playlists, key = { it.id }) { pl ->
                val trackList = entries
                    .filter { it.playlistId == pl.id }
                    .sortedBy { it.position }
                    .mapNotNull { voiceById[it.voiceId] }
                val isExpanded = expandedId == pl.id

                GlassCard(
                    shape = RoundedCornerShape(20.dp),
                    accentGlow = if (isExpanded) MaterialTheme.colorScheme.primary else null,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedId = if (isExpanded) null else pl.id },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VoiceThumbnail(
                            thumbnailPath = trackList.firstOrNull()?.thumbnailPath ?: pl.thumbnailPath,
                            iconName = "MusicNote",
                            title = pl.name,
                            size = 52.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${trackList.size} voice(s)" + if (pl.description.isNotBlank()) " • ${pl.description}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onPlayPlaylist(pl.id) }) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Play playlist", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { expandedId = if (isExpanded) null else pl.id }) {
                            Icon(
                                if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = "Expand playlist"
                            )
                        }
                    }

                    AnimatedVisibility(visible = isExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(onClick = { addTrackPlaylistId = pl.id }) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add Voice")
                                }
                                TextButton(onClick = { editingPlaylist = pl }) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Edit")
                                }
                                TextButton(onClick = { onDeletePlaylist(pl) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = null, tint = StatusError, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Delete", color = StatusError)
                                }
                            }

                            if (trackList.isEmpty()) {
                                Text(
                                    "No voices added to this playlist yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                trackList.forEach { voice ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White.copy(alpha = 0.05f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onPlayVoice(voice, trackList) }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(8.dp)
                                        ) {
                                            VoiceThumbnail(
                                                thumbnailPath = voice.thumbnailPath,
                                                iconName = voice.iconName,
                                                title = voice.title,
                                                size = 40.dp,
                                                cornerRadius = 10.dp
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(voice.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    "${voice.format} • ${FormatUtils.formatDuration(voice.durationMs)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(onClick = { onRemoveVoiceFromPlaylist(pl.id, voice.id) }) {
                                                Icon(Icons.Filled.RemoveCircleOutline, contentDescription = "Remove from playlist", tint = StatusError)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        PlaylistFormDialog(
            title = "Create Playlist",
            initialName = "",
            initialDesc = "",
            onDismiss = { showCreateDialog = false },
            onSave = { name, desc ->
                onCreatePlaylist(name, desc)
                showCreateDialog = false
            }
        )
    }

    editingPlaylist?.let { pl ->
        PlaylistFormDialog(
            title = "Edit Playlist",
            initialName = pl.name,
            initialDesc = pl.description,
            onDismiss = { editingPlaylist = null },
            onSave = { name, desc ->
                onRenamePlaylist(pl, name, desc)
                editingPlaylist = null
            }
        )
    }

    addTrackPlaylistId?.let { plId ->
        AlertDialog(
            onDismissRequest = { addTrackPlaylistId = null },
            containerColor = GlassSurface,
            title = { Text("Add Voices to Playlist") },
            text = {
                if (voices.isEmpty()) {
                    Text("Import voices first in the Library tab.")
                } else {
                    LazyColumn(
                        modifier = Modifier.height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(voices, key = { it.id }) { voice ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.06f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddVoiceToPlaylist(plId, voice.id)
                                        addTrackPlaylistId = null
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    VoiceThumbnail(voice.thumbnailPath, voice.iconName, voice.title, size = 38.dp, cornerRadius = 10.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(voice.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { addTrackPlaylistId = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun PlaylistFormDialog(
    title: String,
    initialName: String,
    initialDesc: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var desc by remember { mutableStateOf(initialDesc) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurface,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist Name") },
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
            TextButton(onClick = { if (name.isNotBlank()) onSave(name, desc) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
