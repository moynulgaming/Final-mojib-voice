package com.example.data.repo

import android.content.Context
import com.example.data.local.MojibDatabase
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistEntryEntity
import com.example.data.local.VoiceCategoryEntity
import com.example.data.local.VoiceItemEntity
import com.example.data.local.VoiceProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

data class StorageStats(
    val audioBytes: Long,
    val thumbnailBytes: Long,
    val cacheBytes: Long,
    val audioFileCount: Int,
    val thumbnailFileCount: Int
) {
    val totalBytes: Long get() = audioBytes + thumbnailBytes + cacheBytes
}

class VoiceRepository(
    private val context: Context,
    private val db: MojibDatabase
) {
    private val profileDao = db.profileDao()
    private val categoryDao = db.categoryDao()
    private val voiceDao = db.voiceDao()
    private val playlistDao = db.playlistDao()
    private val historyDao = db.historyDao()

    val audioDir: File
        get() = File(context.filesDir, "voices").apply { if (!exists()) mkdirs() }

    val thumbnailDir: File
        get() = File(context.filesDir, "thumbnails").apply { if (!exists()) mkdirs() }

    // Profiles
    fun observeProfiles(): Flow<List<VoiceProfileEntity>> = profileDao.observeAllProfiles()
    suspend fun getAllProfiles(): List<VoiceProfileEntity> = profileDao.getAllProfiles()
    suspend fun ensureDefaultProfile(): VoiceProfileEntity {
        val all = profileDao.getAllProfiles()
        if (all.isNotEmpty()) return all.first()
        val id = profileDao.insert(
            VoiceProfileEntity(
                name = "Default",
                description = "Personal voice & sound library",
                iconName = "GraphicEq",
                isDefault = true
            )
        )
        categoryDao.insert(
            VoiceCategoryEntity(
                profileId = id,
                name = "General",
                colorKey = "CYAN",
                iconName = "Folder",
                sortOrder = 0
            )
        )
        return profileDao.getProfileById(id)!!
    }

    suspend fun createProfile(name: String, description: String, iconName: String): Long {
        val id = profileDao.insert(
            VoiceProfileEntity(
                name = name.trim(),
                description = description.trim(),
                iconName = iconName,
                isDefault = false
            )
        )
        categoryDao.insert(
            VoiceCategoryEntity(
                profileId = id,
                name = "General",
                colorKey = "CYAN",
                iconName = "Folder",
                sortOrder = 0
            )
        )
        return id
    }

    suspend fun updateProfile(profile: VoiceProfileEntity) = profileDao.update(profile)

    suspend fun deleteProfile(profile: VoiceProfileEntity) {
        val voices = voiceDao.getByProfile(profile.id)
        voices.forEach { deleteBackingFiles(it) }
        profileDao.delete(profile)
    }

    // Categories
    fun observeCategories(profileId: Long): Flow<List<VoiceCategoryEntity>> =
        categoryDao.observeByProfile(profileId)

    suspend fun getCategories(profileId: Long): List<VoiceCategoryEntity> =
        categoryDao.getByProfile(profileId)

    suspend fun getOrCreateCategory(
        profileId: Long,
        name: String,
        colorKey: String = "CYAN",
        iconName: String = "Folder"
    ): Long {
        val trimmed = name.trim().ifEmpty { "General" }
        categoryDao.findByName(profileId, trimmed)?.let { return it.id }
        return categoryDao.insert(
            VoiceCategoryEntity(
                profileId = profileId,
                name = trimmed,
                colorKey = colorKey,
                iconName = iconName
            )
        )
    }

    suspend fun updateCategory(category: VoiceCategoryEntity) = categoryDao.update(category)
    suspend fun deleteCategory(category: VoiceCategoryEntity) = categoryDao.delete(category)

    // Voices
    fun observeVoices(profileId: Long): Flow<List<VoiceItemEntity>> =
        voiceDao.observeByProfile(profileId)

    fun observeFavorites(profileId: Long): Flow<List<VoiceItemEntity>> =
        voiceDao.observeFavorites(profileId)

    fun observeRecentlyPlayed(profileId: Long): Flow<List<VoiceItemEntity>> =
        voiceDao.observeRecentlyPlayed(profileId)

    fun observeVoice(id: Long): Flow<VoiceItemEntity?> = voiceDao.observeById(id)
    suspend fun getVoice(id: Long): VoiceItemEntity? = voiceDao.getById(id)
    suspend fun getVoices(profileId: Long): List<VoiceItemEntity> = voiceDao.getByProfile(profileId)
    suspend fun insertVoice(item: VoiceItemEntity): Long = voiceDao.insert(item)
    suspend fun updateVoice(item: VoiceItemEntity) = voiceDao.update(item)
    suspend fun setFavorite(id: Long, favorite: Boolean) = voiceDao.setFavorite(id, favorite)
    suspend fun setThumbnail(id: Long, path: String?) {
        val old = voiceDao.getById(id)?.thumbnailPath
        voiceDao.setThumbnail(id, path)
        if (!old.isNullOrBlank() && old != path) {
            safelyDeleteIfUnusedThumbnail(old)
        }
    }

    suspend fun updateAudioSettings(id: Long, volume: Float, speed: Float) =
        voiceDao.updateAudioSettings(id, volume.coerceIn(0f, 1f), speed.coerceIn(0.5f, 2.0f))

    suspend fun recordPlay(item: VoiceItemEntity) {
        val now = System.currentTimeMillis()
        voiceDao.recordPlay(item.id, now)
        historyDao.insert(
            PlaybackHistoryEntity(
                voiceId = item.id,
                voiceTitle = item.title,
                format = item.format,
                thumbnailPath = item.thumbnailPath,
                playedAt = now
            )
        )
    }

    suspend fun duplicateVoice(item: VoiceItemEntity): Long = withContext(Dispatchers.IO) {
        val src = File(item.filePath)
        val newFile = if (src.exists()) {
            val dest = File(audioDir, "copy_${System.currentTimeMillis()}_${src.name}")
            src.copyTo(dest, overwrite = true)
            dest
        } else src

        val newThumb = item.thumbnailPath?.let { tp ->
            val tSrc = File(tp)
            if (tSrc.exists()) {
                val tDest = File(thumbnailDir, "copy_${System.currentTimeMillis()}_${tSrc.name}")
                tSrc.copyTo(tDest, overwrite = true)
                tDest.absolutePath
            } else null
        }

        voiceDao.insert(
            item.copy(
                id = 0,
                title = "${item.title} (Copy)",
                filePath = newFile.absolutePath,
                thumbnailPath = newThumb,
                playCount = 0,
                lastPlayedAt = null,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteVoice(item: VoiceItemEntity) = withContext(Dispatchers.IO) {
        voiceDao.delete(item)
        deleteBackingFiles(item)
    }

    private suspend fun deleteBackingFiles(item: VoiceItemEntity) {
        val allRemaining = voiceDao.getAll()
        if (allRemaining.none { it.filePath == item.filePath }) {
            runCatching { File(item.filePath).delete() }
        }
        item.thumbnailPath?.let { safelyDeleteIfUnusedThumbnail(it) }
    }

    private suspend fun safelyDeleteIfUnusedThumbnail(path: String) {
        val all = voiceDao.getAll()
        if (all.none { it.thumbnailPath == path }) {
            runCatching { File(path).delete() }
        }
    }

    // Playlists
    fun observePlaylists(profileId: Long): Flow<List<PlaylistEntity>> =
        playlistDao.observeByProfile(profileId)

    fun observeAllPlaylistEntries(): Flow<List<PlaylistEntryEntity>> =
        playlistDao.observeAllEntries()

    fun observePlaylistVoices(playlistId: Long): Flow<List<VoiceItemEntity>> =
        playlistDao.observeVoicesForPlaylist(playlistId)

    suspend fun getPlaylistVoices(playlistId: Long): List<VoiceItemEntity> =
        playlistDao.getVoicesForPlaylist(playlistId)

    suspend fun getOrCreatePlaylist(profileId: Long, name: String, description: String = ""): Long {
        val trimmed = name.trim().ifEmpty { "Playlist" }
        playlistDao.findByName(profileId, trimmed)?.let { return it.id }
        return playlistDao.insert(
            PlaylistEntity(profileId = profileId, name = trimmed, description = description)
        )
    }

    suspend fun createPlaylist(profileId: Long, name: String, description: String): Long =
        playlistDao.insert(PlaylistEntity(profileId = profileId, name = name.trim(), description = description.trim()))

    suspend fun updatePlaylist(playlist: PlaylistEntity) = playlistDao.update(playlist)
    suspend fun deletePlaylist(playlist: PlaylistEntity) = playlistDao.delete(playlist)

    suspend fun addVoiceToPlaylist(playlistId: Long, voiceId: Long) {
        val pos = playlistDao.nextPosition(playlistId)
        playlistDao.insertEntry(PlaylistEntryEntity(playlistId = playlistId, voiceId = voiceId, position = pos))
    }

    suspend fun removeVoiceFromPlaylist(playlistId: Long, voiceId: Long) =
        playlistDao.removeEntry(playlistId, voiceId)

    // History
    fun observeHistory(): Flow<List<PlaybackHistoryEntity>> = historyDao.observeHistory()
    suspend fun clearHistory() = historyDao.clearAll()

    // Storage Monitor
    suspend fun computeStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val audioFiles = audioDir.listFiles().orEmpty().filter { it.isFile }
        val thumbFiles = thumbnailDir.listFiles().orEmpty().filter { it.isFile }
        val cacheBytes = context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        StorageStats(
            audioBytes = audioFiles.sumOf { it.length() },
            thumbnailBytes = thumbFiles.sumOf { it.length() },
            cacheBytes = cacheBytes,
            audioFileCount = audioFiles.size,
            thumbnailFileCount = thumbFiles.size
        )
    }

    suspend fun cleanOrphanedFilesAndCache(): Int = withContext(Dispatchers.IO) {
        val voices = voiceDao.getAll()
        val activeAudio = voices.map { it.filePath }.toSet()
        val activeThumbs = voices.mapNotNull { it.thumbnailPath }.toSet()
        var removed = 0
        audioDir.listFiles().orEmpty().forEach {
            if (it.isFile && it.absolutePath !in activeAudio && it.delete()) removed++
        }
        thumbnailDir.listFiles().orEmpty().forEach {
            if (it.isFile && it.absolutePath !in activeThumbs && it.delete()) removed++
        }
        context.cacheDir.listFiles().orEmpty().forEach {
            if (it.deleteRecursively()) removed++
        }
        removed
    }
}
