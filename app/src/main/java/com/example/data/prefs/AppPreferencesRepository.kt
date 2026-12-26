package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.audio.AudioOutputMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mojib_voice_prefs")

enum class AccentTheme(val label: String) {
    ELECTRIC_CYAN("Electric Cyan"),
    NEON_VIOLET("Neon Violet"),
    CYBER_BLUE("Cyber Blue"),
    EMERALD_PULSE("Emerald Pulse")
}

enum class PopupThemeStyle(val label: String) {
    GLASS_DARK("AMOLED Glass"),
    CYBER_BORDER("Cyber Neon"),
    MINIMAL_SOFT("Minimal Matte")
}

enum class LibraryViewMode { GRID, LIST }

enum class LibrarySortMode(val label: String) {
    NEWEST("Newest"),
    NAME_ASC("Name A-Z"),
    MOST_PLAYED("Most Played"),
    DURATION("Duration")
}

data class AppPreferences(
    val onboardingCompleted: Boolean = false,
    val activeProfileId: Long = 1L,
    val accentTheme: AccentTheme = AccentTheme.ELECTRIC_CYAN,
    val amoledPureBlack: Boolean = true,
    val glassIntensity: Float = 0.72f,
    val lowRamMode: Boolean = false,
    val batteryFriendlyService: Boolean = true,
    val globalVolume: Float = 1.0f,
    val defaultSpeed: Float = 1.0f,
    val sleepTimerMinutes: Int = 0,
    val rememberLastPlayed: Boolean = true,
    val lastPlayedVoiceId: Long = -1L,
    val repeatEnabled: Boolean = false,
    val autoPlayNext: Boolean = false,
    val audioOutputMode: AudioOutputMode = AudioOutputMode.LOCAL_PREVIEW,
    val popupSizeDp: Float = 260f,
    val popupAlpha: Float = 0.92f,
    val popupPosX: Int = 24,
    val popupPosY: Int = 260,
    val popupTheme: PopupThemeStyle = PopupThemeStyle.GLASS_DARK,
    val popupShowThumbnails: Boolean = true,
    val popupAutoHideAfterPlay: Boolean = false,
    val popupCollapsedByDefault: Boolean = true,
    val libraryViewMode: LibraryViewMode = LibraryViewMode.GRID,
    val librarySortMode: LibrarySortMode = LibrarySortMode.NEWEST,
    val updateServerUrl: String = "",
    val autoCheckUpdates: Boolean = true,
    val youtubePromptDismissed: Boolean = false
)

class AppPreferencesRepository(private val context: Context) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ACTIVE_PROFILE_ID = longPreferencesKey("active_profile_id")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val AMOLED_PURE_BLACK = booleanPreferencesKey("amoled_pure_black")
        val GLASS_INTENSITY = floatPreferencesKey("glass_intensity")
        val LOW_RAM_MODE = booleanPreferencesKey("low_ram_mode")
        val BATTERY_FRIENDLY_SERVICE = booleanPreferencesKey("battery_friendly_service")
        val GLOBAL_VOLUME = floatPreferencesKey("global_volume")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val SLEEP_TIMER_MINUTES = intPreferencesKey("sleep_timer_minutes")
        val REMEMBER_LAST_PLAYED = booleanPreferencesKey("remember_last_played")
        val LAST_PLAYED_VOICE_ID = longPreferencesKey("last_played_voice_id")
        val REPEAT_ENABLED = booleanPreferencesKey("repeat_enabled")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val AUDIO_OUTPUT_MODE = stringPreferencesKey("audio_output_mode")
        val POPUP_SIZE_DP = floatPreferencesKey("popup_size_dp")
        val POPUP_ALPHA = floatPreferencesKey("popup_alpha")
        val POPUP_POS_X = intPreferencesKey("popup_pos_x")
        val POPUP_POS_Y = intPreferencesKey("popup_pos_y")
        val POPUP_THEME = stringPreferencesKey("popup_theme")
        val POPUP_SHOW_THUMBNAILS = booleanPreferencesKey("popup_show_thumbnails")
        val POPUP_AUTO_HIDE = booleanPreferencesKey("popup_auto_hide")
        val POPUP_COLLAPSED = booleanPreferencesKey("popup_collapsed")
        val LIBRARY_VIEW_MODE = stringPreferencesKey("library_view_mode")
        val LIBRARY_SORT_MODE = stringPreferencesKey("library_sort_mode")
        val UPDATE_SERVER_URL = stringPreferencesKey("update_server_url")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val YOUTUBE_PROMPT_DISMISSED = booleanPreferencesKey("youtube_prompt_dismissed")
    }

    val preferences: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            activeProfileId = prefs[Keys.ACTIVE_PROFILE_ID] ?: 1L,
            accentTheme = runCatching {
                AccentTheme.valueOf(prefs[Keys.ACCENT_THEME] ?: AccentTheme.ELECTRIC_CYAN.name)
            }.getOrDefault(AccentTheme.ELECTRIC_CYAN),
            amoledPureBlack = prefs[Keys.AMOLED_PURE_BLACK] ?: true,
            glassIntensity = prefs[Keys.GLASS_INTENSITY] ?: 0.72f,
            lowRamMode = prefs[Keys.LOW_RAM_MODE] ?: false,
            batteryFriendlyService = prefs[Keys.BATTERY_FRIENDLY_SERVICE] ?: true,
            globalVolume = prefs[Keys.GLOBAL_VOLUME] ?: 1.0f,
            defaultSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
            sleepTimerMinutes = prefs[Keys.SLEEP_TIMER_MINUTES] ?: 0,
            rememberLastPlayed = prefs[Keys.REMEMBER_LAST_PLAYED] ?: true,
            lastPlayedVoiceId = prefs[Keys.LAST_PLAYED_VOICE_ID] ?: -1L,
            repeatEnabled = prefs[Keys.REPEAT_ENABLED] ?: false,
            autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: false,
            audioOutputMode = runCatching {
                AudioOutputMode.valueOf(prefs[Keys.AUDIO_OUTPUT_MODE] ?: AudioOutputMode.LOCAL_PREVIEW.name)
            }.getOrDefault(AudioOutputMode.LOCAL_PREVIEW),
            popupSizeDp = prefs[Keys.POPUP_SIZE_DP] ?: 260f,
            popupAlpha = prefs[Keys.POPUP_ALPHA] ?: 0.92f,
            popupPosX = prefs[Keys.POPUP_POS_X] ?: 24,
            popupPosY = prefs[Keys.POPUP_POS_Y] ?: 260,
            popupTheme = runCatching {
                PopupThemeStyle.valueOf(prefs[Keys.POPUP_THEME] ?: PopupThemeStyle.GLASS_DARK.name)
            }.getOrDefault(PopupThemeStyle.GLASS_DARK),
            popupShowThumbnails = prefs[Keys.POPUP_SHOW_THUMBNAILS] ?: true,
            popupAutoHideAfterPlay = prefs[Keys.POPUP_AUTO_HIDE] ?: false,
            popupCollapsedByDefault = prefs[Keys.POPUP_COLLAPSED] ?: true,
            libraryViewMode = runCatching {
                LibraryViewMode.valueOf(prefs[Keys.LIBRARY_VIEW_MODE] ?: LibraryViewMode.GRID.name)
            }.getOrDefault(LibraryViewMode.GRID),
            librarySortMode = runCatching {
                LibrarySortMode.valueOf(prefs[Keys.LIBRARY_SORT_MODE] ?: LibrarySortMode.NEWEST.name)
            }.getOrDefault(LibrarySortMode.NEWEST),
            updateServerUrl = prefs[Keys.UPDATE_SERVER_URL] ?: "",
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            youtubePromptDismissed = prefs[Keys.YOUTUBE_PROMPT_DISMISSED] ?: false
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) = context.dataStore.edit {
        it[Keys.ONBOARDING_COMPLETED] = completed
    }

    suspend fun setActiveProfileId(id: Long) = context.dataStore.edit {
        it[Keys.ACTIVE_PROFILE_ID] = id
    }

    suspend fun setAccentTheme(theme: AccentTheme) = context.dataStore.edit {
        it[Keys.ACCENT_THEME] = theme.name
    }

    suspend fun setAmoledPureBlack(enabled: Boolean) = context.dataStore.edit {
        it[Keys.AMOLED_PURE_BLACK] = enabled
    }

    suspend fun setGlassIntensity(value: Float) = context.dataStore.edit {
        it[Keys.GLASS_INTENSITY] = value.coerceIn(0.2f, 1.0f)
    }

    suspend fun setLowRamMode(enabled: Boolean) = context.dataStore.edit {
        it[Keys.LOW_RAM_MODE] = enabled
    }

    suspend fun setBatteryFriendlyService(enabled: Boolean) = context.dataStore.edit {
        it[Keys.BATTERY_FRIENDLY_SERVICE] = enabled
    }

    suspend fun setGlobalVolume(volume: Float) = context.dataStore.edit {
        it[Keys.GLOBAL_VOLUME] = volume.coerceIn(0f, 1f)
    }

    suspend fun setDefaultSpeed(speed: Float) = context.dataStore.edit {
        it[Keys.DEFAULT_SPEED] = speed.coerceIn(0.5f, 2.0f)
    }

    suspend fun setSleepTimerMinutes(minutes: Int) = context.dataStore.edit {
        it[Keys.SLEEP_TIMER_MINUTES] = minutes.coerceAtLeast(0)
    }

    suspend fun setRememberLastPlayed(enabled: Boolean) = context.dataStore.edit {
        it[Keys.REMEMBER_LAST_PLAYED] = enabled
    }

    suspend fun setLastPlayedVoiceId(id: Long) = context.dataStore.edit {
        it[Keys.LAST_PLAYED_VOICE_ID] = id
    }

    suspend fun setRepeatEnabled(enabled: Boolean) = context.dataStore.edit {
        it[Keys.REPEAT_ENABLED] = enabled
    }

    suspend fun setAutoPlayNext(enabled: Boolean) = context.dataStore.edit {
        it[Keys.AUTO_PLAY_NEXT] = enabled
    }

    suspend fun setAudioOutputMode(mode: AudioOutputMode) = context.dataStore.edit {
        it[Keys.AUDIO_OUTPUT_MODE] = mode.name
    }

    suspend fun setPopupSizeDp(size: Float) = context.dataStore.edit {
        it[Keys.POPUP_SIZE_DP] = size.coerceIn(200f, 360f)
    }

    suspend fun setPopupAlpha(alpha: Float) = context.dataStore.edit {
        it[Keys.POPUP_ALPHA] = alpha.coerceIn(0.45f, 1.0f)
    }

    suspend fun setPopupPosition(x: Int, y: Int) = context.dataStore.edit {
        it[Keys.POPUP_POS_X] = x
        it[Keys.POPUP_POS_Y] = y
    }

    suspend fun setPopupTheme(theme: PopupThemeStyle) = context.dataStore.edit {
        it[Keys.POPUP_THEME] = theme.name
    }

    suspend fun setPopupShowThumbnails(show: Boolean) = context.dataStore.edit {
        it[Keys.POPUP_SHOW_THUMBNAILS] = show
    }

    suspend fun setPopupAutoHide(autoHide: Boolean) = context.dataStore.edit {
        it[Keys.POPUP_AUTO_HIDE] = autoHide
    }

    suspend fun setPopupCollapsedByDefault(collapsed: Boolean) = context.dataStore.edit {
        it[Keys.POPUP_COLLAPSED] = collapsed
    }

    suspend fun setLibraryViewMode(mode: LibraryViewMode) = context.dataStore.edit {
        it[Keys.LIBRARY_VIEW_MODE] = mode.name
    }

    suspend fun setLibrarySortMode(mode: LibrarySortMode) = context.dataStore.edit {
        it[Keys.LIBRARY_SORT_MODE] = mode.name
    }

    suspend fun setUpdateServerUrl(url: String) = context.dataStore.edit {
        it[Keys.UPDATE_SERVER_URL] = url.trim()
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) = context.dataStore.edit {
        it[Keys.AUTO_CHECK_UPDATES] = enabled
    }

    suspend fun setYoutubePromptDismissed(dismissed: Boolean) = context.dataStore.edit {
        it[Keys.YOUTUBE_PROMPT_DISMISSED] = dismissed
    }
}
