package com.example.audio

import android.content.Context
import android.media.AudioAttributes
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

data class PlaybackState(
    val currentVoice: VoiceItemEntity? = null,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 1.0f,
    val speed: Float = 1.0f,
    val globalVolume: Float = 1.0f,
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
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    fun setGlobalVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        _state.update { it.copy(globalVolume = clamped) }
        applyVolume()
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

        releasePlayer()
        val effectiveVolume = voice.volume.coerceIn(0f, 1f)
        val effectiveSpeed = voice.speed.coerceIn(0.5f, 2.0f)

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnPreparedListener { player ->
                    val combined = (effectiveVolume * _state.value.globalVolume).coerceIn(0f, 1f)
                    player.setVolume(combined, combined)
                    applySpeed(player, effectiveSpeed)
                    player.start()
                    _state.update {
                        it.copy(
                            currentVoice = voice,
                            isPlaying = true,
                            isPaused = false,
                            positionMs = 0L,
                            durationMs = player.duration.toLong().coerceAtLeast(voice.durationMs),
                            volume = effectiveVolume,
                            speed = effectiveSpeed,
                            queue = queue,
                            queueIndex = queueIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0)),
                            errorMessage = null
                        )
                    }
                    startProgressPolling()
                    scope.launch(Dispatchers.IO) {
                        onVoiceStarted(voice)
                    }
                }
                setOnCompletionListener {
                    handleCompletion(voice)
                }
                setOnErrorListener { _, what, extra ->
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            isPaused = false,
                            errorMessage = "Playback error ($what/$extra)"
                        )
                    }
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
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
        if (current == null) {
            _state.value.currentVoice?.let { playVoice(it, _state.value.queue.ifEmpty { listOf(it) }, _state.value.queueIndex.coerceAtLeast(0)) }
            return
        }
        try {
            if (current.isPlaying) {
                current.pause()
                _state.update { it.copy(isPlaying = false, isPaused = true) }
            } else {
                current.start()
                _state.update { it.copy(isPlaying = true, isPaused = false, errorMessage = null) }
                startProgressPolling()
            }
        } catch (_: Exception) {
            _state.value.currentVoice?.let { playVoice(it) }
        }
    }

    fun stop() {
        releasePlayer()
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
        val target = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
        runCatching {
            mp.seekTo(target.toInt())
            _state.update { it.copy(positionMs = target) }
        }
    }

    fun setVoiceVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _state.update { it.copy(volume = clamped) }
        applyVolume()
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _state.update { it.copy(speed = clamped) }
        mediaPlayer?.let { applySpeed(it, clamped) }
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
            _state.update {
                it.copy(isPlaying = false, isPaused = false, positionMs = 0L)
            }
        }
    }

    private fun applyVolume() {
        val s = _state.value
        val combined = (s.volume * s.globalVolume).coerceIn(0f, 1f)
        runCatching { mediaPlayer?.setVolume(combined, combined) }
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

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer
                if (mp != null && _state.value.isPlaying) {
                    runCatching {
                        val pos = mp.currentPosition.toLong().coerceAtLeast(0L)
                        val dur = mp.duration.toLong().coerceAtLeast(_state.value.durationMs)
                        _state.update { it.copy(positionMs = pos, durationMs = dur) }
                    }
                }
                delay(200L)
            }
        }
    }

    private fun releasePlayer() {
        progressJob?.cancel()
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
        sleepTimerJob?.cancel()
        releasePlayer()
    }
}
