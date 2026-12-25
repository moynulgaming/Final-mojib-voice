package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        VoiceProfileEntity::class,
        VoiceCategoryEntity::class,
        VoiceItemEntity::class,
        PlaylistEntity::class,
        PlaylistEntryEntity::class,
        PlaybackHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MojibDatabase : RoomDatabase() {
    abstract fun profileDao(): VoiceProfileDao
    abstract fun categoryDao(): VoiceCategoryDao
    abstract fun voiceDao(): VoiceItemDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun historyDao(): PlaybackHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: MojibDatabase? = null

        fun getInstance(context: Context): MojibDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MojibDatabase::class.java,
                    "mojib_voice.db"
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                val instance = getInstance(context)
                                if (instance.profileDao().count() == 0) {
                                    // Create a single neutral default workspace profile (no game-specific presets).
                                    val defaultId = instance.profileDao().insert(
                                        VoiceProfileEntity(
                                            name = "Default",
                                            description = "Personal voice & sound library",
                                            iconName = "GraphicEq",
                                            isDefault = true
                                        )
                                    )
                                    instance.categoryDao().insert(
                                        VoiceCategoryEntity(
                                            profileId = defaultId,
                                            name = "General",
                                            colorKey = "CYAN",
                                            iconName = "Folder",
                                            sortOrder = 0
                                        )
                                    )
                                }
                            }
                        }
                    })
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
