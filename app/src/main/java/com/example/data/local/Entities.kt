package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "voice_profiles")
data class VoiceProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val iconName: String = "GraphicEq",
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "voice_categories",
    foreignKeys = [
        ForeignKey(
            entity = VoiceProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class VoiceCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val name: String,
    val colorKey: String = "CYAN",
    val iconName: String = "Folder",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "voice_items",
    foreignKeys = [
        ForeignKey(
            entity = VoiceProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = VoiceCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("profileId"), Index("categoryId"), Index("title")]
)
data class VoiceItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val categoryId: Long? = null,
    val title: String,
    val filePath: String,
    val originalFileName: String,
    val mimeType: String = "audio/mpeg",
    val format: String = "MP3",
    val durationMs: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val thumbnailPath: String? = null,
    val iconName: String = "RecordVoiceOver",
    val note: String = "",
    val isFavorite: Boolean = false,
    val volume: Float = 1.0f,
    val speed: Float = 1.0f,
    val playCount: Int = 0,
    val lastPlayedAt: Long? = null,
    val sortOrder: Int = 0,
    val sourcePackName: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlists",
    foreignKeys = [
        ForeignKey(
            entity = VoiceProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val name: String,
    val description: String = "",
    val thumbnailPath: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_entries",
    primaryKeys = ["playlistId", "voiceId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = VoiceItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["voiceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("voiceId")]
)
data class PlaylistEntryEntity(
    val playlistId: Long,
    val voiceId: Long,
    val position: Int = 0
)

@Entity(tableName = "playback_history")
data class PlaybackHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val voiceId: Long,
    val voiceTitle: String,
    val format: String = "MP3",
    val thumbnailPath: String? = null,
    val playedAt: Long = System.currentTimeMillis()
)
