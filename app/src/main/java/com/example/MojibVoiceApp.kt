package com.example

import android.app.Application
import com.example.audio.AudioImportManager
import com.example.audio.VoiceAudioPlayer
import com.example.data.local.MojibDatabase
import com.example.data.prefs.AppPreferencesRepository
import com.example.data.repo.VoiceRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AppContainer(app: Application) {
    val database: MojibDatabase = MojibDatabase.getInstance(app)
    val repository: VoiceRepository = VoiceRepository(app, database)
    val preferences: AppPreferencesRepository = AppPreferencesRepository(app)
    val importManager: AudioImportManager = AudioImportManager(app, repository)
    val audioPlayer: VoiceAudioPlayer = VoiceAudioPlayer(
        context = app,
        onVoiceStarted = { voice ->
            repository.recordPlay(voice)
            preferences.setLastPlayedVoiceId(voice.id)
        }
    )

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val profile = repository.ensureDefaultProfile()
            val prefs = preferences.preferences.first()
            if (prefs.activeProfileId <= 0L) {
                preferences.setActiveProfileId(profile.id)
            }
            audioPlayer.setGlobalVolume(prefs.globalVolume)
            audioPlayer.setRepeatEnabled(prefs.repeatEnabled)
            audioPlayer.setAutoPlayNext(prefs.autoPlayNext)
            audioPlayer.setOutputMode(prefs.audioOutputMode)
            if (prefs.rememberLastPlayed && prefs.lastPlayedVoiceId > 0L) {
                repository.getVoice(prefs.lastPlayedVoiceId)?.let { last ->
                    audioPlayer.loadIdleVoice(last)
                }
            }
        }
    }
}

class MojibVoiceApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
