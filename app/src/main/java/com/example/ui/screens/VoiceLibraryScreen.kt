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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.FormatUtils
import com.example.audio.PlaybackState
import com.example.data.local.PlaylistEntity
import com.example.data.local.VoiceCategoryEntity
import com.example.data.local.VoiceItemEntity
import com.example.data.prefs.LibrarySortMode
import com.example.data.prefs.LibraryViewMode
import com.example.ui.components.GlassCard
import com.example.ui.components.VoiceIconCatalog
import com.example.ui.components.VoiceThumbnail
import com.example.ui.theme.FavoriteGold
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.StatusError

@Composable
fun VoiceLibraryScreen(
    voices: List<VoiceItemEntity>,
    categories: List<VoiceCategoryEntity>,
    playlists: List<PlaylistEntity>,
    playback: PlaybackState,
    viewMode: LibraryViewMode,
    sortMode: LibrarySortMode,
    onChangeViewMode: (LibraryViewMode) -> Unit,
    onChangeSortMode: (LibrarySortMode) -> Unit,
    onImportAudio: (Long?) -> Unit,
    onImportZipPack: (Long?) -> Unit,
    onShowJsonGuide: () -> Unit,
    onPickImageForVoice: (Long) -> Unit,
    onRemoveImageForVoice: (Long) -> Unit,
    onCreateCategory: (String, String) -> Unit,
    onDeleteCategory: (VoiceCategoryEntity) -> Unit,
    onPlayVoice: (VoiceItemEntity, List<VoiceItemEntity>) -> Unit,
    onToggleFavorite: (VoiceItemEntity) -> Unit,
    onDuplicateVoice: (VoiceItemEntity) -> Unit,
    onDeleteVoice: (VoiceItemEntity) -> Unit,
    onUpdateVoiceDetails: (VoiceItemEntity, String, String, Long?, String) -> Unit,
    onAddVoiceToPlaylist: (Long, Long) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var editingVoice by remember { mutableStateOf<VoiceItemEntity?>(null) }
    var playlistTargetVoice by remember { mutableStateOf<VoiceItemEntity?>(null) }
    var infoVoice by remember { mutableStateOf<VoiceItemEntity?>(null) }

    val filtered = remember(voices, searchQuery, selectedCategoryId, favoritesOnly, sortMode) {
        val base = voices.filter { v ->
            val matchesCat = selectedCategoryId == null || v.categoryId == selectedCategoryId
            val matchesFav = !favoritesOnly || v.isFavorite
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                v.title.contains(q, ignoreCase = true) ||
                v.originalFileName.contains(q, ignoreCase = true) ||
                v.note.contains(q, ignoreCase = true) ||
                v.sourcePackName.orEmpty().contains(q, ignoreCase = true)
            matchesCat && matchesFav && matchesQuery
        }
        when (sortMode) {
            LibrarySortMode.NEWEST -> base.sortedByDescending { it.createdAt }
            LibrarySortMode.NAME_ASC -> base.sortedBy { it.title.lowercase() }
            LibrarySortMode.MOST_PLAYED -> base.sortedByDescending { it.playCount }
            LibrarySortMode.DURATION -> base.sortedByDescending { it.durationMs }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("voice_library_screen")
    ) {
        // Header & Import Bar
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Voice Library", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onShowJsonGuide, modifier = Modifier.testTag("library_json_guide_button")) {
                        Icon(Icons.Filled.HelpOutline, contentDescription = "ZIP JSON pack guide", tint = MaterialTheme.colorScheme.primary)
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }, modifier = Modifier.testTag("library_sort_button")) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort voices")
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                            containerColor = GlassSurfaceHigh
                        ) {
                            LibrarySortMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            mode.label,
                                            color = if (mode == sortMode) MaterialTheme.colorScheme.primary else Color.White
                                        )
                                    },
                                    onClick = {
                                        onChangeSortMode(mode)
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            onChangeViewMode(if (viewMode == LibraryViewMode.GRID) LibraryViewMode.LIST else LibraryViewMode.GRID)
                        },
                        modifier = Modifier.testTag("library_view_toggle")
                    ) {
                        Icon(
                            imageVector = if (viewMode == LibraryViewMode.GRID) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                            contentDescription = "Toggle grid or list view"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Primary Import Actions Row: Audio Files + ZIP Pack (with JSON)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onImportZipPack(selectedCategoryId) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("library_import_zip_button")
                ) {
                    Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import Pack (ZIP)", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onImportAudio(selectedCategoryId) },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("library_import_audio_button")
                ) {
                    Icon(Icons.Filled.AudioFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Audio", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search Field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search voices, packs, notes...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_search_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Categories Strip
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    FilterChip(
                        selected = selectedCategoryId == null && !favoritesOnly,
                        onClick = {
                            selectedCategoryId = null
                            favoritesOnly = false
                        },
                        label = { Text("All (${voices.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
                item {
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        label = { Text("Favorites") },
                        leadingIcon = {
                            Icon(Icons.Filled.Favorite, contentDescription = null, tint = FavoriteGold, modifier = Modifier.size(16.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = FavoriteGold.copy(alpha = 0.2f),
                            selectedLabelColor = FavoriteGold
                        )
                    )
                }
                items(categories, key = { it.id }) { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = {
                            selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id
                        },
                        label = { Text(cat.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VoiceIconCatalog.colorForKey(cat.colorKey).copy(alpha = 0.24f),
                            selectedLabelColor = VoiceIconCatalog.colorForKey(cat.colorKey)
                        )
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = { showAddCategoryDialog = true },
                        label = { Text("Category") },
                        leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("add_category_chip")
                    )
                }
            }
        }

        // Content Grid or List
        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(shape = RoundedCornerShape(24.dp)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            Icons.Filled.FolderZip,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (voices.isEmpty()) "No voices imported yet" else "No matching voices",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tap Import Pack (ZIP) to unpack multiple audios + images guided by a .json file, or tap Add Audio for individual clips.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (viewMode == LibraryViewMode.GRID) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { voice ->
                    VoiceGridCard(
                        voice = voice,
                        isPlaying = playback.currentVoice?.id == voice.id && playback.isPlaying,
                        onPlay = { onPlayVoice(voice, filtered) },
                        onToggleFavorite = { onToggleFavorite(voice) },
                        onPickImage = { onPickImageForVoice(voice.id) },
                        onEdit = { editingVoice = voice },
                        onDuplicate = { onDuplicateVoice(voice) },
                        onAddToPlaylist = { playlistTargetVoice = voice },
                        onShowInfo = { infoVoice = voice },
                        onDelete = { onDeleteVoice(voice) }
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { voice ->
                    VoiceListCard(
                        voice = voice,
                        categoryName = categories.firstOrNull { it.id == voice.categoryId }?.name,
                        isPlaying = playback.currentVoice?.id == voice.id && playback.isPlaying,
                        onPlay = { onPlayVoice(voice, filtered) },
                        onToggleFavorite = { onToggleFavorite(voice) },
                        onPickImage = { onPickImageForVoice(voice.id) },
                        onEdit = { editingVoice = voice },
                        onDuplicate = { onDuplicateVoice(voice) },
                        onAddToPlaylist = { playlistTargetVoice = voice },
                        onShowInfo = { infoVoice = voice },
                        onDelete = { onDeleteVoice(voice) }
                    )
                }
            }
        }
    }

    if (showAddCategoryDialog) {
        AddCategoryDialog(
            onDismiss = { showAddCategoryDialog = false },
            onConfirm = { name, colorKey ->
                onCreateCategory(name, colorKey)
                showAddCategoryDialog = false
            }
        )
    }

    editingVoice?.let { voice ->
        EditVoiceDialog(
            voice = voice,
            categories = categories,
            onDismiss = { editingVoice = null },
            onPickImage = { onPickImageForVoice(voice.id) },
            onRemoveImage = { onRemoveImageForVoice(voice.id) },
            onSave = { title, note, catId, iconName ->
                onUpdateVoiceDetails(voice, title, note, catId, iconName)
                editingVoice = null
            }
        )
    }

    playlistTargetVoice?.let { voice ->
        AlertDialog(
            onDismissRequest = { playlistTargetVoice = null },
            containerColor = GlassSurface,
            title = { Text("Add to Playlist") },
            text = {
                if (playlists.isEmpty()) {
                    Text("Create a playlist in the Playlists tab first.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        playlists.forEach { pl ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.06f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddVoiceToPlaylist(pl.id, voice.id)
                                        playlistTargetVoice = null
                                    }
                            ) {
                                Text(
                                    text = pl.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { playlistTargetVoice = null }) { Text("Close") }
            }
        )
    }

    infoVoice?.let { voice ->
        AlertDialog(
            onDismissRequest = { infoVoice = null },
            containerColor = GlassSurface,
            title = { Text(voice.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoRow("Format", voice.format)
                    InfoRow("File Size", FormatUtils.formatFileSize(voice.fileSizeBytes))
                    InfoRow("Duration", FormatUtils.formatDuration(voice.durationMs))
                    InfoRow("Original File", voice.originalFileName)
                    InfoRow("Play Count", voice.playCount.toString())
                    voice.sourcePackName?.let { InfoRow("Source Pack", it) }
                    if (voice.note.isNotBlank()) InfoRow("Note", voice.note)
                }
            },
            confirmButton = {
                TextButton(onClick = { infoVoice = null }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun VoiceGridCard(
    voice: VoiceItemEntity,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPickImage: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShowInfo: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    GlassCard(
        shape = RoundedCornerShape(20.dp),
        accentGlow = if (isPlaying) MaterialTheme.colorScheme.primary else null,
        contentPadding = PaddingValues(10.dp),
        onClick = onPlay
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            VoiceThumbnail(
                thumbnailPath = voice.thumbnailPath,
                iconName = voice.iconName,
                title = voice.title,
                size = 136.dp,
                cornerRadius = 14.dp,
                isPlaying = isPlaying,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.1f)
            )
            // Quick Favorite toggle
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
            ) {
                Icon(
                    imageVector = if (voice.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "Favorite ${voice.title}",
                    tint = if (voice.isFavorite) FavoriteGold else Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            // Format badge
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
            ) {
                Text(
                    text = voice.format,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = voice.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${FormatUtils.formatDuration(voice.durationMs)} • ${FormatUtils.formatFileSize(voice.fileSizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                VoiceOverflowMenu(
                    expanded = showMenu,
                    onDismiss = { showMenu = false },
                    onPickImage = onPickImage,
                    onEdit = onEdit,
                    onAddToPlaylist = onAddToPlaylist,
                    onDuplicate = onDuplicate,
                    onShowInfo = onShowInfo,
                    onDelete = onDelete
                )
            }
        }
    }
}

@Composable
private fun VoiceListCard(
    voice: VoiceItemEntity,
    categoryName: String?,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPickImage: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShowInfo: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    GlassCard(
        shape = RoundedCornerShape(18.dp),
        accentGlow = if (isPlaying) MaterialTheme.colorScheme.primary else null,
        contentPadding = PaddingValues(10.dp),
        onClick = onPlay
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            VoiceThumbnail(
                thumbnailPath = voice.thumbnailPath,
                iconName = voice.iconName,
                title = voice.title,
                size = 56.dp,
                cornerRadius = 14.dp,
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
                    text = buildString {
                        append(voice.format)
                        append(" • ")
                        append(FormatUtils.formatDuration(voice.durationMs))
                        if (!categoryName.isNullOrBlank()) append(" • $categoryName")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (voice.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "Favorite ${voice.title}",
                    tint = if (voice.isFavorite) FavoriteGold else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onPlay) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Play", tint = MaterialTheme.colorScheme.primary)
            }
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                }
                VoiceOverflowMenu(
                    expanded = showMenu,
                    onDismiss = { showMenu = false },
                    onPickImage = onPickImage,
                    onEdit = onEdit,
                    onAddToPlaylist = onAddToPlaylist,
                    onDuplicate = onDuplicate,
                    onShowInfo = onShowInfo,
                    onDelete = onDelete
                )
            }
        }
    }
}

@Composable
private fun VoiceOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onPickImage: () -> Unit,
    onEdit: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDuplicate: () -> Unit,
    onShowInfo: () -> Unit,
    onDelete: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceHigh
    ) {
        DropdownMenuItem(
            text = { Text("Attach / Change Image") },
            leadingIcon = { Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            onClick = { onDismiss(); onPickImage() }
        )
        DropdownMenuItem(
            text = { Text("Edit Details & Category") },
            leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
            onClick = { onDismiss(); onEdit() }
        )
        DropdownMenuItem(
            text = { Text("Add to Playlist") },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
            onClick = { onDismiss(); onAddToPlaylist() }
        )
        DropdownMenuItem(
            text = { Text("Duplicate") },
            leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
            onClick = { onDismiss(); onDuplicate() }
        )
        DropdownMenuItem(
            text = { Text("Audio Info") },
            leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
            onClick = { onDismiss(); onShowInfo() }
        )
        DropdownMenuItem(
            text = { Text("Delete", color = StatusError) },
            leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = StatusError) },
            onClick = { onDismiss(); onDelete() }
        )
    }
}

@Composable
private fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var colorKey by remember { mutableStateOf("CYAN") }
    val colors = listOf("CYAN", "VIOLET", "BLUE", "EMERALD")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurface,
        title = { Text("New Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    colors.forEach { key ->
                        val c = VoiceIconCatalog.colorForKey(key)
                        Surface(
                            shape = CircleShape,
                            color = c,
                            border = if (key == colorKey) BorderStroke(3.dp, Color.White) else null,
                            modifier = Modifier
                                .size(34.dp)
                                .clickable { colorKey = key }
                        ) {}
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onConfirm(name, colorKey) }) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditVoiceDialog(
    voice: VoiceItemEntity,
    categories: List<VoiceCategoryEntity>,
    onDismiss: () -> Unit,
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onSave: (String, String, Long?, String) -> Unit
) {
    var title by remember { mutableStateOf(voice.title) }
    var note by remember { mutableStateOf(voice.note) }
    var selectedCatId by remember { mutableStateOf(voice.categoryId) }
    var selectedIcon by remember { mutableStateOf(voice.iconName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurface,
        title = { Text("Edit Voice") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    VoiceThumbnail(
                        thumbnailPath = voice.thumbnailPath,
                        iconName = selectedIcon,
                        title = title,
                        size = 56.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = onPickImage) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Choose Image")
                        }
                        if (!voice.thumbnailPath.isNullOrBlank()) {
                            TextButton(onClick = onRemoveImage) {
                                Text("Remove Image", color = StatusError)
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note / Description") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Category", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCatId == null,
                            onClick = { selectedCatId = null },
                            label = { Text("None") }
                        )
                    }
                    items(categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = selectedCatId == cat.id,
                            onClick = { selectedCatId = cat.id },
                            label = { Text(cat.name) }
                        )
                    }
                }
                Text("Fallback Icon", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(VoiceIconCatalog.iconNames) { iconName ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selectedIcon == iconName) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f),
                            border = if (selectedIcon == iconName) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier
                                .size(42.dp)
                                .clickable { selectedIcon = iconName }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    VoiceIconCatalog.iconFor(iconName),
                                    contentDescription = iconName,
                                    tint = if (selectedIcon == iconName) MaterialTheme.colorScheme.primary else Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(title, note, selectedCatId, selectedIcon) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
