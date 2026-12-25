package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VoiceProfileDao {
    @Query("SELECT * FROM voice_profiles ORDER BY isDefault DESC, createdAt ASC")
    fun observeAllProfiles(): Flow<List<VoiceProfileEntity>>

    @Query("SELECT * FROM voice_profiles ORDER BY isDefault DESC, createdAt ASC")
    suspend fun getAllProfiles(): List<VoiceProfileEntity>

    @Query("SELECT * FROM voice_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileById(id: Long): VoiceProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: VoiceProfileEntity): Long

    @Update
    suspend fun update(profile: VoiceProfileEntity)

    @Delete
    suspend fun delete(profile: VoiceProfileEntity)

    @Query("SELECT COUNT(*) FROM voice_profiles")
    suspend fun count(): Int
}

@Dao
interface VoiceCategoryDao {
    @Query("SELECT * FROM voice_categories WHERE profileId = :profileId ORDER BY sortOrder ASC, name ASC")
    fun observeByProfile(profileId: Long): Flow<List<VoiceCategoryEntity>>

    @Query("SELECT * FROM voice_categories WHERE profileId = :profileId ORDER BY sortOrder ASC, name ASC")
    suspend fun getByProfile(profileId: Long): List<VoiceCategoryEntity>

    @Query("SELECT * FROM voice_categories WHERE profileId = :profileId AND LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findByName(profileId: Long, name: String): VoiceCategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: VoiceCategoryEntity): Long

    @Update
    suspend fun update(category: VoiceCategoryEntity)

    @Delete
    suspend fun delete(category: VoiceCategoryEntity)
}

@Dao
interface VoiceItemDao {
    @Query("SELECT * FROM voice_items WHERE profileId = :profileId ORDER BY sortOrder ASC, createdAt DESC")
    fun observeByProfile(profileId: Long): Flow<List<VoiceItemEntity>>

    @Query("SELECT * FROM voice_items WHERE profileId = :profileId ORDER BY sortOrder ASC, createdAt DESC")
    suspend fun getByProfile(profileId: Long): List<VoiceItemEntity>

    @Query("SELECT * FROM voice_items ORDER BY createdAt DESC")
    suspend fun getAll(): List<VoiceItemEntity>

    @Query("SELECT * FROM voice_items WHERE profileId = :profileId AND isFavorite = 1 ORDER BY lastPlayedAt DESC, title ASC")
    fun observeFavorites(profileId: Long): Flow<List<VoiceItemEntity>>

    @Query("SELECT * FROM voice_items WHERE profileId = :profileId AND lastPlayedAt IS NOT NULL ORDER BY lastPlayedAt DESC LIMIT 12")
    fun observeRecentlyPlayed(profileId: Long): Flow<List<VoiceItemEntity>>

    @Query("SELECT * FROM voice_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): VoiceItemEntity?

    @Query("SELECT * FROM voice_items WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<VoiceItemEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: VoiceItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<VoiceItemEntity>): List<Long>

    @Update
    suspend fun update(item: VoiceItemEntity)

    @Query("UPDATE voice_items SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE voice_items SET thumbnailPath = :thumbnailPath WHERE id = :id")
    suspend fun setThumbnail(id: Long, thumbnailPath: String?)

    @Query("UPDATE voice_items SET playCount = playCount + 1, lastPlayedAt = :timestamp WHERE id = :id")
    suspend fun recordPlay(id: Long, timestamp: Long)

    @Query("UPDATE voice_items SET volume = :volume, speed = :speed WHERE id = :id")
    suspend fun updateAudioSettings(id: Long, volume: Float, speed: Float)

    @Delete
    suspend fun delete(item: VoiceItemEntity)

    @Query("DELETE FROM voice_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COALESCE(SUM(fileSizeBytes), 0) FROM voice_items")
    fun observeTotalAudioBytes(): Flow<Long>
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists WHERE profileId = :profileId ORDER BY createdAt DESC")
    fun observeByProfile(profileId: Long): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE profileId = :profileId ORDER BY createdAt DESC")
    suspend fun getByProfile(profileId: Long): List<PlaylistEntity>

    @Query("SELECT * FROM playlists WHERE profileId = :profileId AND LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findByName(profileId: Long, name: String): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(playlist: PlaylistEntity): Long

    @Update
    suspend fun update(playlist: PlaylistEntity)

    @Delete
    suspend fun delete(playlist: PlaylistEntity)

    @Query("SELECT * FROM playlist_entries ORDER BY position ASC")
    fun observeAllEntries(): Flow<List<PlaylistEntryEntity>>

    @Query("SELECT v.* FROM voice_items v INNER JOIN playlist_entries pe ON v.id = pe.voiceId WHERE pe.playlistId = :playlistId ORDER BY pe.position ASC")
    fun observeVoicesForPlaylist(playlistId: Long): Flow<List<VoiceItemEntity>>

    @Query("SELECT v.* FROM voice_items v INNER JOIN playlist_entries pe ON v.id = pe.voiceId WHERE pe.playlistId = :playlistId ORDER BY pe.position ASC")
    suspend fun getVoicesForPlaylist(playlistId: Long): List<VoiceItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: PlaylistEntryEntity)

    @Query("DELETE FROM playlist_entries WHERE playlistId = :playlistId AND voiceId = :voiceId")
    suspend fun removeEntry(playlistId: Long, voiceId: Long)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_entries WHERE playlistId = :playlistId")
    suspend fun nextPosition(playlistId: Long): Int
}

@Dao
interface PlaybackHistoryDao {
    @Query("SELECT * FROM playback_history ORDER BY playedAt DESC LIMIT 100")
    fun observeHistory(): Flow<List<PlaybackHistoryEntity>>

    @Insert
    suspend fun insert(entry: PlaybackHistoryEntity)

    @Query("DELETE FROM playback_history")
    suspend fun clearAll()
}
