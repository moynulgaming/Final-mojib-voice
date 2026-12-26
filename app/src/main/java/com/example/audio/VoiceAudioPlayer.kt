package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import com.example.data.local.VoiceItemEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

data class PlaybackState(
    val currentVoice: VoiceItemEntity? = null,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val isMuted: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 1.0f,
    val speed: Float = 1.0f,
    val globalVolume: Float = 1.0f,
    val cleanMixMode: Boolean = true,
    val sleepTimerRemainingMs: Long = 0L,
    val queue: List<VoiceItemEntity> = emptyList(),
    val queueIndex: Int = -1,
    val errorMessage: String? = null
) {
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

class VoiceAudioPlayer(
    private val context: Context,
    private val onVoiceStarted: suspend (VoiceItemEntity) -> Unit,
    private val onPlaybackFinished: (VoiceItemEntity) -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val playToken = AtomicInteger(0)

    private var mediaPlayer: MediaPlayer? = null
    private var focusRequest: AudioFocusRequest? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var isPrepared = false

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val musicAttributes: AudioAttributes
        get() = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            // CONTENT_TYPE_MUSIC avoids narrowband speech/AGC processing that degrades background audio
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (!_state.value.cleanMixMode) {
                    applyVolume(duckFactor = 0.35f)
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> applyVolume(duckFactor = 1.0f)
            AudioManager.AUDIOFOCUS_LOSS -> {
                if (!_state.value.cleanMixMode) {
                    stop()
                }
            }
        }
    }

    fun setGlobalVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        _state.update { it.copy(globalVolume = clamped, isMuted = if (clamped > 0f) false else it.isMuted) }
        applyVolume()
    }

    fun setCleanMixMode(enabled: Boolean) {
        _state.update { it.copy(cleanMixMode = enabled) }
        applyVolume()
    }

    fun toggleMute() {
        _state.update { it.copy(isMuted = !it.isMuted) }
        applyVolume()
    }

    fun toggleOrPlayVoice(voice: VoiceItemEntity, queue: List<VoiceItemEntity> = listOf(voice)) {
        val s = _state.value
        if (s.currentVoice?.id == voice.id && (s.isPlaying || s.isPaused)) {
            stop()
            return
        }
        val index = queue.indexOfFirst { it.id == voice.id }.coerceAtLeast(0)
        playVoice(voice, queue, index)
    }

    fun playVoice(voice: VoiceItemEntity, queue: List<VoiceItemEntity> = listOf(voice), queueIndex: Int = 0) {
        val file = File(voice.filePath)
        if (!file.exists()) {
            _state.update {
                it.copy(
                    currentVoice = voice,
                    isPlaying = false,
                    isPaused = false,
                    errorMessage = "Audio file not found: ${voice.originalFileName}"
                )
            }
            return
        }

        val token = playToken.incrementAndGet()
        releasePlayer()
        val effectiveVolume = voice.volume.coerceIn(0f, 1f)
        val effectiveSpeed = voice.speed.coerceIn(0.5f, 2.0f)

        _state.update {
            it.copy(
                currentVoice = voice,
                isPlaying = false,
                isPaused = false,
                positionMs = 0L,
                durationMs = voice.durationMs,
                volume = effectiveVolume,
                speed = effectiveSpeed,
                queue = queue,
                queueIndex = queueIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0)),
                errorMessage = null
            )
        }

        requestCleanAudioFocus()

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(musicAttributes)
                setDataSource(file.absolutePath)
                setOnPreparedListener { player ->
                    // Ignore stale preparation if user stopped or switched tracks
                    if (token != playToken.get()) {
                        runCatching {
                            player.reset()
                            player.release()
                        }
                        return@setOnPreparedListener
                    }
                    isPrepared = true
                    applyVolumeOnPlayer(player, effectiveVolume, _state.value.globalVolume, _state.value.isMuted)
                    applySpeed(player, effectiveSpeed)
                    player.start()
                    _state.update {
                        it.copy(
                            currentVoice = voice,
                            isPlaying = true,
                            isPaused = false,
                            positionMs = 0L,
                            durationMs = player.duration.toLong().coerceAtLeast(voice.durationMs),
                            errorMessage = null
                        )
                    }
                    startProgressPolling()
                    scope.launch(Dispatchers.IO) {
                        onVoiceStarted(voice)
                    }
                }
                setOnCompletionListener {
                    if (token == playToken.get()) {
                        handleCompletion(voice)
                    }
                }
                setOnErrorListener { _, what, extra ->
                    if (token == playToken.get()) {
                        abandonAudioFocus()
                        _state.update {
                            it.copy(
                                isPlaying = false,
                                isPaused = false,
                                errorMessage = "Playback error ($what/$extra)"
                            )
                        }
                    }
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
            abandonAudioFocus()
            _state.update {
                it.copy(
                    isPlaying = false,
                    isPaused = false,
                    errorMessage = e.message ?: "Unable to play audio file"
                )
            }
        }
    }

    fun playQueue(voices: List<VoiceItemEntity>, startIndex: Int = 0) {
        if (voices.isEmpty()) return
        val idx = startIndex.coerceIn(0, voices.lastIndex)
        playVoice(voices[idx], voices, idx)
    }

    fun togglePlayPause() {
        val current = mediaPlayer
        if (current == null || !isPrepared) {
            _state.value.currentVoice?.let {
                playVoice(
                    it,
                    _state.value.queue.ifEmpty { listOf(it) },
                    _state.value.queueIndex.coerceAtLeast(0)
                )
            }
            return
        }
        try {
            if (current.isPlaying) {
                current.pause()
                progressJob?.cancel()
                abandonAudioFocus()
                _state.update { it.copy(isPlaying = false, isPaused = true) }
            } else {
                requestCleanAudioFocus()
                applyVolume()
                current.start()
                _state.update { it.copy(isPlaying = true, isPaused = false, errorMessage = null) }
                startProgressPolling()
            }
        } catch (_: Exception) {
            _state.value.currentVoice?.let { playVoice(it) }
        }
    }

    fun stop() {
        // Bump token FIRST so any in-flight prepareAsync callback is ignored cleanly
        playToken.incrementAndGet()
        releasePlayer()
        abandonAudioFocus()
        _state.update {
            it.copy(
                isPlaying = false,
                isPaused = false,
                positionMs = 0L,
                errorMessage = null
            )
        }
    }

    fun seekTo(positionMs: Long) {
        val mp = mediaPlayer ?: return
        if (!isPrepared) return
        val target = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
        runCatching {
            mp.seekTo(target.toInt())
            _state.update { it.copy(positionMs = target) }
        }
    }

    fun setVoiceVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _state.update { it.copy(volume = clamped, isMuted = if (clamped > 0f) false else it.isMuted) }
        applyVolume()
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _state.update { it.copy(speed = clamped) }
        if (isPrepared) {
            mediaPlayer?.let { applySpeed(it, clamped) }
        }
    }

    fun playNext() {
        val s = _state.value
        if (s.queue.size <= 1) return
        val next = (s.queueIndex + 1) % s.queue.size
        playVoice(s.queue[next], s.queue, next)
    }

    fun playPrevious() {
        val s = _state.value
        if (s.queue.size <= 1) {
            seekTo(0L)
            return
        }
        val prev = if (s.queueIndex <= 0) s.queue.lastIndex else s.queueIndex - 1
        playVoice(s.queue[prev], s.queue, prev)
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingMs = 0L) }
            return
        }
        val endAt = System.currentTimeMillis() + minutes * 60_000L
        _state.update { it.copy(sleepTimerRemainingMs = minutes * 60_000L) }
        sleepTimerJob = scope.launch {
            while (isActive) {
                val rem = endAt - System.currentTimeMillis()
                if (rem <= 0L) {
                    _state.update { it.copy(sleepTimerRemainingMs = 0L) }
                    stop()
                    break
                }
                _state.update { it.copy(sleepTimerRemainingMs = rem) }
                delay(1000L)
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun loadIdleVoice(voice: VoiceItemEntity) {
        if (_state.value.currentVoice == null) {
            _state.update {
                it.copy(
                    currentVoice = voice,
                    durationMs = voice.durationMs,
                    volume = voice.volume,
                    speed = voice.speed,
                    queue = listOf(voice),
                    queueIndex = 0
                )
            }
        }
    }

    fun syncVoiceMetadata(updated: VoiceItemEntity) {
        _state.update { s ->
            val current = if (s.currentVoice?.id == updated.id) updated else s.currentVoice
            val queue = s.queue.map { if (it.id == updated.id) updated else it }
            s.copy(currentVoice = current, queue = queue)
        }
    }

    private fun handleCompletion(finished: VoiceItemEntity) {
        val s = _state.value
        onPlaybackFinished(finished)
        if (s.queue.size > 1 && s.queueIndex < s.queue.lastIndex) {
            val nextIdx = s.queueIndex + 1
            playVoice(s.queue[nextIdx], s.queue, nextIdx)
        } else {
            progressJob?.cancel()
            abandonAudioFocus()
            _state.update {
                it.copy(isPlaying = false, isPaused = false, positionMs = 0L)
            }
        }
    }

    private fun applyVolume(duckFactor: Float = 1.0f) {
        val mp = mediaPlayer ?: return
        if (!isPrepared) return
        val s = _state.value
        applyVolumeOnPlayer(mp, s.volume, s.globalVolume, s.isMuted, duckFactor)
    }

    private fun applyVolumeOnPlayer(
        player: MediaPlayer,
        voiceVol: Float,
        globalVol: Float,
        muted: Boolean,
        duckFactor: Float = 1.0f
    ) {
        val linear = if (muted) 0f else (voiceVol * globalVol * duckFactor).coerceIn(0f, 1f)
        // Gentle perceptual curve keeps low monitor levels quiet and prevents clipping distortion
        val scaled = if (linear <= 0f) 0f else (linear * linear).coerceIn(0.01f, 1.0f)
        runCatching { player.setVolume(scaled, scaled) }
    }

    private fun applySpeed(player: MediaPlayer, speed: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val wasPlaying = player.isPlaying
                val params = PlaybackParams().setSpeed(speed.coerceIn(0.5f, 2.0f))
                player.playbackParams = params
                if (!wasPlaying && player.isPlaying) {
                    player.pause()
                }
            }
        }
    }

    private fun requestCleanAudioFocus() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(musicAttributes)
                    .setWillPauseWhenDucked(false)
                    .setOnAudioFocusChangeListener(focusChangeListener)
                    .build()
                focusRequest = req
                audioManager.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    focusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        }
    }

    private fun abandonAudioFocus() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(focusChangeListener)
            }
        }
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer
                if (mp != null && isPrepared && _state.value.isPlaying) {
                    runCatching {
                        val pos = mp.currentPosition.toLong().coerceAtLeast(0L)
                        val dur = mp.duration.toLong().coerceAtLeast(_state.value.durationMs)
                        _state.update { it.copy(positionMs = pos, durationMs = dur) }
                    }
                }
                delay(250L)
            }
        }
    }

    private fun releasePlayer() {
        progressJob?.cancel()
        isPrepared = false
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        }
        mediaPlayer = null
    }

    fun release() {
        playToken.incrementAndGet()
        sleepTimerJob?.cancel()
        releasePlayer()
        abandonAudioFocus()
    }
}
