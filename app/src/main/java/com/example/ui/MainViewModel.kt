package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MojibVoiceApp
import com.example.audio.AudioOutputMode
import com.example.audio.ImportResult
import com.example.audio.PlaybackState
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistEntryEntity
import com.example.data.local.VoiceCategoryEntity
import com.example.data.local.VoiceItemEntity
import com.example.data.local.VoiceProfileEntity
import com.example.data.prefs.AccentTheme
import com.example.data.prefs.AppPreferences
import com.example.data.prefs.LibrarySortMode
import com.example.data.prefs.LibraryViewMode
import com.example.data.prefs.PopupThemeStyle
import com.example.data.repo.StorageStats
import com.example.service.FloatingVoiceService
import com.example.system.AppUpdateChecker
import com.example.system.CompatibilityManager
import com.example.system.SystemCapabilitySnapshot
import com.example.system.UpdateCheckState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiToast {
    data class Success(val message: String) : UiToast
    data class Error(val message: String) : UiToast
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as MojibVoiceApp).container
    private val repo = container.repository
    private val prefsRepo = container.preferences
    private val importer = container.importManager
    private val player = container.audioPlayer

    val preferences: StateFlow<AppPreferences> = prefsRepo.preferences.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        AppPreferences()
    )

    val playbackState: StateFlow<PlaybackState> = player.state
    val isOverlayServiceRunning: StateFlow<Boolean> = FloatingVoiceService.isRunning

    val profiles: StateFlow<List<VoiceProfileEntity>> = repo.observeProfiles().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    private val activeProfileIdFlow = preferences.map { it.activeProfileId }.distinctUntilChanged()

    val categories: StateFlow<List<VoiceCategoryEntity>> = activeProfileIdFlow
        .flatMapLatest { repo.observeCategories(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val voices: StateFlow<List<VoiceItemEntity>> = activeProfileIdFlow
        .flatMapLatest { repo.observeVoices(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favorites: StateFlow<List<VoiceItemEntity>> = activeProfileIdFlow
        .flatMapLatest { repo.observeFavorites(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayed: StateFlow<List<VoiceItemEntity>> = activeProfileIdFlow
        .flatMapLatest { repo.observeRecentlyPlayed(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistEntity>> = activeProfileIdFlow
        .flatMapLatest { repo.observePlaylists(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlistEntries: StateFlow<List<PlaylistEntryEntity>> = repo.observeAllPlaylistEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<PlaybackHistoryEntity>> = repo.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _toast = MutableStateFlow<UiToast?>(null)
    val toast: StateFlow<UiToast?> = _toast.asStateFlow()

    private val _lastImportResult = MutableStateFlow<ImportResult?>(null)
    val lastImportResult: StateFlow<ImportResult?> = _lastImportResult.asStateFlow()

    private val _capabilities = MutableStateFlow(CompatibilityManager.inspect(application))
    val capabilities: StateFlow<SystemCapabilitySnapshot> = _capabilities.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats(0, 0, 0, 0, 0))
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _updateState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val updateState: StateFlow<UpdateCheckState> = _updateState.asStateFlow()

    init {
        refreshStorageStats()
        viewModelScope.launch {
            preferences.collect { p ->
                if (_updateState.value is UpdateCheckState.Idle && p.autoCheckUpdates && p.updateServerUrl.isNotBlank()) {
                    checkForUpdates(p.updateServerUrl, silentIfUpToDate = true)
                }
            }
        }
    }

    fun checkForUpdates(urlOverride: String? = null, silentIfUpToDate: Boolean = false) {
        val url = (urlOverride ?: preferences.value.updateServerUrl).trim()
        viewModelScope.launch {
            _updateState.value = UpdateCheckState.Checking
            val result = AppUpdateChecker.check(url)
            _updateState.value = result
            if (!silentIfUpToDate) {
                when (result) {
                    is UpdateCheckState.NoServerConfigured ->
                        _toast.value = UiToast.Error("Add your online update.json server URL first")
                    is UpdateCheckState.UpToDate ->
                        _toast.value = UiToast.Success("You're on the latest version (v${result.currentVersionName})")
                    is UpdateCheckState.UpdateAvailable ->
                        _toast.value = UiToast.Success("Update available: v${result.info.latestVersionName}")
                    is UpdateCheckState.Error ->
                        _toast.value = UiToast.Error("Update check failed: ${result.message}")
                    else -> Unit
                }
            }
        }
    }

    fun saveUpdateServerAndCheck(url: String) {
        viewModelScope.launch {
            val trimmed = url.trim()
            prefsRepo.setUpdateServerUrl(trimmed)
            checkForUpdates(trimmed, silentIfUpToDate = false)
        }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoCheckUpdates(enabled) }
    }

    fun dismissYoutubePrompt() {
        viewModelScope.launch { prefsRepo.setYoutubePromptDismissed(true) }
    }

    fun clearToast() { _toast.value = null }
    fun clearImportResult() { _lastImportResult.value = null }
    fun clearPlayerError() { player.clearError() }

    fun refreshCapabilities() {
        _capabilities.value = CompatibilityManager.inspect(getApplication())
        player.refreshRoutingReport()
    }

    fun refreshAudioRouting() {
        player.refreshRoutingReport()
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = repo.computeStorageStats()
        }
    }

    fun cleanUnusedStorage() {
        viewModelScope.launch {
            val removed = repo.cleanOrphanedFilesAndCache()
            refreshStorageStats()
            _toast.value = UiToast.Success("Cleaned $removed temporary/unused file(s)")
        }
    }

    // Onboarding
    fun completeOnboarding() {
        viewModelScope.launch { prefsRepo.setOnboardingCompleted(true) }
    }

    // Profiles
    fun switchProfile(profileId: Long) {
        viewModelScope.launch {
            prefsRepo.setActiveProfileId(profileId)
            _toast.value = UiToast.Success("Switched workspace profile")
        }
    }

    fun createProfile(name: String, description: String, iconName: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repo.createProfile(name, description, iconName)
            prefsRepo.setActiveProfileId(id)
            _toast.value = UiToast.Success("Created profile \"$name\"")
        }
    }

    fun renameProfile(profile: VoiceProfileEntity, newName: String, newDesc: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            repo.updateProfile(profile.copy(name = newName.trim(), description = newDesc.trim()))
            _toast.value = UiToast.Success("Updated profile")
        }
    }

    fun deleteProfile(profile: VoiceProfileEntity) {
        viewModelScope.launch {
            if (profiles.value.size <= 1) {
                _toast.value = UiToast.Error("At least one profile must remain")
                return@launch
            }
            repo.deleteProfile(profile)
            val fallback = repo.ensureDefaultProfile()
            if (preferences.value.activeProfileId == profile.id) {
                prefsRepo.setActiveProfileId(fallback.id)
            }
            refreshStorageStats()
            _toast.value = UiToast.Success("Deleted profile \"${profile.name}\"")
        }
    }

    // Categories
    fun createCategory(name: String, colorKey: String = "CYAN", iconName: String = "Folder") {
        if (name.isBlank()) return
        viewModelScope.launch {
            repo.getOrCreateCategory(preferences.value.activeProfileId, name, colorKey, iconName)
            _toast.value = UiToast.Success("Added category \"$name\"")
        }
    }

    fun renameCategory(category: VoiceCategoryEntity, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            repo.updateCategory(category.copy(name = newName.trim()))
            _toast.value = UiToast.Success("Renamed category")
        }
    }

    fun deleteCategory(category: VoiceCategoryEntity) {
        viewModelScope.launch {
            repo.deleteCategory(category)
            _toast.value = UiToast.Success("Removed category \"${category.name}\"")
        }
    }

    // Import & Export
    fun importAudioFiles(uris: List<Uri>, targetCategoryId: Long?) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = importer.importAudioUris(
                uris = uris,
                profileId = preferences.value.activeProfileId,
                defaultCategoryId = targetCategoryId
            )
            _isBusy.value = false
            refreshStorageStats()
            if (result.error != null) {
                _toast.value = UiToast.Error(result.error)
            } else {
                _lastImportResult.value = result
                _toast.value = UiToast.Success("Imported ${result.importedVoices} voice file(s)")
            }
        }
    }

    fun importZipPack(zipUri: Uri, fallbackCategoryId: Long?) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = importer.importZipPack(
                zipUri = zipUri,
                profileId = preferences.value.activeProfileId,
                fallbackCategoryId = fallbackCategoryId
            )
            _isBusy.value = false
            refreshStorageStats()
            if (result.error != null) {
                _toast.value = UiToast.Error(result.error)
            } else {
                _lastImportResult.value = result
                val summary = buildString {
                    append("Unpacked ${result.importedVoices} voice(s)")
                    if (result.attachedThumbnails > 0) append(", ${result.attachedThumbnails} image(s)")
                    if (result.createdCategories > 0) append(", ${result.createdCategories} categor(y/ies)")
                }
                _toast.value = UiToast.Success(summary)
            }
        }
    }

    fun exportCurrentProfileToZip(destUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val activeProfile = profiles.value.firstOrNull { it.id == preferences.value.activeProfileId }
            val result = importer.exportProfileToZip(
                destUri = destUri,
                profileId = preferences.value.activeProfileId,
                profileName = activeProfile?.name ?: "Mojib Voice Pack"
            )
            _isBusy.value = false
            result.onSuccess { count ->
                _toast.value = UiToast.Success("Exported $count voice(s) with manifest.json to ZIP")
            }.onFailure { err ->
                _toast.value = UiToast.Error("Export failed: ${err.message ?: "Unknown error"}")
            }
        }
    }

    // Voice CRUD & Thumbnails
    fun attachThumbnailToVoice(voiceId: Long, imageUri: Uri) {
        viewModelScope.launch {
            val savedPath = importer.saveThumbnailFromUri(imageUri)
            if (savedPath != null) {
                repo.setThumbnail(voiceId, savedPath)
                repo.getVoice(voiceId)?.let { player.syncVoiceMetadata(it) }
                refreshStorageStats()
                _toast.value = UiToast.Success("Voice image updated")
            } else {
                _toast.value = UiToast.Error("Could not read selected image")
            }
        }
    }

    fun removeThumbnailFromVoice(voiceId: Long) {
        viewModelScope.launch {
            repo.setThumbnail(voiceId, null)
            repo.getVoice(voiceId)?.let { player.syncVoiceMetadata(it) }
            refreshStorageStats()
            _toast.value = UiToast.Success("Voice image removed")
        }
    }

    fun updateVoiceDetails(
        voice: VoiceItemEntity,
        title: String,
        note: String,
        categoryId: Long?,
        iconName: String
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val updated = voice.copy(
                title = title.trim(),
                note = note.trim(),
                categoryId = categoryId,
                iconName = iconName
            )
            repo.updateVoice(updated)
            player.syncVoiceMetadata(updated)
            _toast.value = UiToast.Success("Saved changes")
        }
    }

    fun toggleFavorite(voice: VoiceItemEntity) {
        viewModelScope.launch {
            val next = !voice.isFavorite
            repo.setFavorite(voice.id, next)
            player.syncVoiceMetadata(voice.copy(isFavorite = next))
        }
    }

    fun duplicateVoice(voice: VoiceItemEntity) {
        viewModelScope.launch {
            repo.duplicateVoice(voice)
            refreshStorageStats()
            _toast.value = UiToast.Success("Duplicated \"${voice.title}\"")
        }
    }

    fun deleteVoice(voice: VoiceItemEntity) {
        viewModelScope.launch {
            if (playbackState.value.currentVoice?.id == voice.id) {
                player.stop()
            }
            repo.deleteVoice(voice)
            refreshStorageStats()
            _toast.value = UiToast.Success("Deleted \"${voice.title}\"")
        }
    }

    // Playback
    fun playVoice(voice: VoiceItemEntity, queue: List<VoiceItemEntity> = voices.value) {
        val list = queue.ifEmpty { listOf(voice) }
        val index = list.indexOfFirst { it.id == voice.id }.coerceAtLeast(0)
        player.playVoice(voice, list, index)
    }

    fun toggleOrPlayVoice(voice: VoiceItemEntity, queue: List<VoiceItemEntity> = voices.value) {
        val list = queue.ifEmpty { listOf(voice) }
        player.toggleOrPlayVoice(voice, list)
    }

    fun toggleMute() = player.toggleMute()

    fun playPlaylist(playlistId: Long) {
        viewModelScope.launch {
            val list = repo.getPlaylistVoices(playlistId)
            if (list.isEmpty()) {
                _toast.value = UiToast.Error("Playlist is empty")
            } else {
                player.playQueue(list, 0)
            }
        }
    }

    fun togglePlayPause() = player.togglePlayPause()
    fun playExplicit() = player.playExplicit()
    fun pausePlayback() = player.pause()
    fun stopPlayback() = player.stop()
    fun seekTo(ms: Long) = player.seekTo(ms)
    fun playNext() = player.playNext()
    fun playPrevious() = player.playPrevious()

    fun setRepeatEnabled(enabled: Boolean) {
        player.setRepeatEnabled(enabled)
        viewModelScope.launch { prefsRepo.setRepeatEnabled(enabled) }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        player.setAutoPlayNext(enabled)
        viewModelScope.launch { prefsRepo.setAutoPlayNext(enabled) }
    }

    fun setAudioOutputMode(mode: AudioOutputMode) {
        player.setOutputMode(mode)
        viewModelScope.launch { prefsRepo.setAudioOutputMode(mode) }
    }

    fun startTransmission() {
        player.startTransmission()
        viewModelScope.launch { prefsRepo.setAudioOutputMode(AudioOutputMode.GAME_VOICE_CHAT) }
    }

    fun stopTransmission() {
        player.stopTransmission()
    }

    fun setCurrentVoiceVolume(volume: Float) {
        player.setVoiceVolume(volume)
        val current = playbackState.value.currentVoice ?: return
        viewModelScope.launch {
            repo.updateAudioSettings(current.id, volume, playbackState.value.speed)
        }
    }

    fun setCurrentVoiceSpeed(speed: Float) {
        player.setSpeed(speed)
        val current = playbackState.value.currentVoice ?: return
        viewModelScope.launch {
            repo.updateAudioSettings(current.id, playbackState.value.volume, speed)
        }
    }

    fun setSleepTimer(minutes: Int) {
        player.startSleepTimer(minutes)
        viewModelScope.launch { prefsRepo.setSleepTimerMinutes(minutes) }
        _toast.value = if (minutes > 0) {
            UiToast.Success("Sleep timer set for $minutes min")
        } else {
            UiToast.Success("Sleep timer disabled")
        }
    }

    // Playlists
    fun createPlaylist(name: String, description: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repo.createPlaylist(preferences.value.activeProfileId, name, description)
            _toast.value = UiToast.Success("Created playlist \"$name\"")
        }
    }

    fun renamePlaylist(playlist: PlaylistEntity, name: String, description: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repo.updatePlaylist(playlist.copy(name = name.trim(), description = description.trim()))
            _toast.value = UiToast.Success("Updated playlist")
        }
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            repo.deletePlaylist(playlist)
            _toast.value = UiToast.Success("Deleted playlist")
        }
    }

    fun addVoiceToPlaylist(playlistId: Long, voiceId: Long) {
        viewModelScope.launch {
            repo.addVoiceToPlaylist(playlistId, voiceId)
            _toast.value = UiToast.Success("Added voice to playlist")
        }
    }

    fun removeVoiceFromPlaylist(playlistId: Long, voiceId: Long) {
        viewModelScope.launch {
            repo.removeVoiceFromPlaylist(playlistId, voiceId)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repo.clearHistory()
            _toast.value = UiToast.Success("Playback history cleared")
        }
    }

    // Settings
    fun setAccentTheme(theme: AccentTheme) = viewModelScope.launch { prefsRepo.setAccentTheme(theme) }
    fun setAmoledPureBlack(enabled: Boolean) = viewModelScope.launch { prefsRepo.setAmoledPureBlack(enabled) }
    fun setGlassIntensity(value: Float) = viewModelScope.launch { prefsRepo.setGlassIntensity(value) }
    fun setLowRamMode(enabled: Boolean) = viewModelScope.launch { prefsRepo.setLowRamMode(enabled) }
    fun setBatteryFriendlyService(enabled: Boolean) = viewModelScope.launch { prefsRepo.setBatteryFriendlyService(enabled) }
    fun setGlobalVolume(vol: Float) {
        player.setGlobalVolume(vol)
        viewModelScope.launch { prefsRepo.setGlobalVolume(vol) }
    }
    fun setDefaultSpeed(speed: Float) = viewModelScope.launch { prefsRepo.setDefaultSpeed(speed) }
    fun setRememberLastPlayed(enabled: Boolean) = viewModelScope.launch { prefsRepo.setRememberLastPlayed(enabled) }
    fun setPopupSizeDp(size: Float) = viewModelScope.launch { prefsRepo.setPopupSizeDp(size) }
    fun setPopupAlpha(alpha: Float) = viewModelScope.launch { prefsRepo.setPopupAlpha(alpha) }
    fun setPopupTheme(style: PopupThemeStyle) = viewModelScope.launch { prefsRepo.setPopupTheme(style) }
    fun setPopupShowThumbnails(show: Boolean) = viewModelScope.launch { prefsRepo.setPopupShowThumbnails(show) }
    fun setPopupAutoHide(autoHide: Boolean) = viewModelScope.launch { prefsRepo.setPopupAutoHide(autoHide) }
    fun setPopupCollapsedByDefault(collapsed: Boolean) = viewModelScope.launch { prefsRepo.setPopupCollapsedByDefault(collapsed) }
    fun setLibraryViewMode(mode: LibraryViewMode) = viewModelScope.launch { prefsRepo.setLibraryViewMode(mode) }
    fun setLibrarySortMode(mode: LibrarySortMode) = viewModelScope.launch { prefsRepo.setLibrarySortMode(mode) }
}
