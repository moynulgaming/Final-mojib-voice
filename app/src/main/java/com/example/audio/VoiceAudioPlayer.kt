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
import kotlinx.coroutines.cancel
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
    val repeatEnabled: Boolean = false,
    val autoPlayNext: Boolean = false,
    val outputMode: AudioOutputMode = AudioOutputMode.LOCAL_PREVIEW,
    val transmissionState: TransmissionState = TransmissionState.IDLE,
    val routingReport: AudioRoutingReport = AudioRoutingReport(),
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
    private val playerLock = Any()

    private var mediaPlayer: MediaPlayer? = null
    private var focusRequest: AudioFocusRequest? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var isPrepared = false
    private var resumedAfterCallPause = false

    private val _state = MutableStateFlow(
        PlaybackState(routingReport = AudioRoutingManager.inspect(context, AudioOutputMode.LOCAL_PREVIEW))
    )
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val musicAttributes: AudioAttributes
        get() = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

    // Always respect system audio focus changes and phone call interruptions
    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                applyVolume(duckFactor = 0.30f)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                applyVolume(duckFactor = 1.0f)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                // Phone calls, alarms, or voice assistants — pause cleanly and never auto-restart
                if (_state.value.isPlaying) {
                    resumedAfterCallPause = false
                    pauseInternal(
                        transmissionOverride = if (isCallActive()) {
                            TransmissionState.PAUSED_FOR_CALL
                        } else {
                            _state.value.transmissionState
                        },
                        message = if (isCallActive()) "Paused due to incoming/active phone call" else null
                    )
                }
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                // Permanent focus loss — stop and release immediately
                stop()
            }
        }
    }

    fun refreshRoutingReport(): AudioRoutingReport {
        val report = AudioRoutingManager.inspect(context, _state.value.outputMode)
        _state.update { s ->
            val nextTransmission = when {
                report.isInCallOrRing && s.isPlaying -> TransmissionState.PAUSED_FOR_CALL
                s.outputMode == AudioOutputMode.GAME_VOICE_CHAT && !report.canTransmitToVoiceChat ->
                    TransmissionState.UNAVAILABLE
                s.outputMode == AudioOutputMode.LOCAL_PREVIEW && s.transmissionState == TransmissionState.UNAVAILABLE ->
                    TransmissionState.IDLE
                else -> s.transmissionState
            }
            s.copy(routingReport = report, transmissionState = nextTransmission)
        }
        return report
    }

    fun setOutputMode(mode: AudioOutputMode) {
        val report = AudioRoutingManager.inspect(context, mode)
        val currentlyPlaying = _state.value.isPlaying || _state.value.isPaused
        if (mode == AudioOutputMode.GAME_VOICE_CHAT && !report.canTransmitToVoiceChat) {
            // Stop any active speaker playback immediately when switching to Game Voice Chat
            if (currentlyPlaying) {
                stop()
            }
            _state.update {
                it.copy(
                    outputMode = mode,
                    routingReport = report,
                    transmissionState = TransmissionState.UNAVAILABLE,
                    errorMessage = null
                )
            }
        } else {
            _state.update {
                it.copy(
                    outputMode = mode,
                    routingReport = report,
                    transmissionState = TransmissionState.IDLE,
                    errorMessage = null
                )
            }
        }
    }

    fun setRepeatEnabled(enabled: Boolean) {
        _state.update { it.copy(repeatEnabled = enabled) }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        _state.update { it.copy(autoPlayNext = enabled) }
    }

    fun setGlobalVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        _state.update { it.copy(globalVolume = clamped, isMuted = if (clamped > 0f) false else it.isMuted) }
        applyVolume()
    }

    fun toggleMute() {
        _state.update { it.copy(isMuted = !it.isMuted) }
        applyVolume()
    }

    fun startTransmission(voice: VoiceItemEntity? = _state.value.currentVoice) {
        val report = AudioRoutingManager.inspect(context, AudioOutputMode.GAME_VOICE_CHAT)
        _state.update { it.copy(outputMode = AudioOutputMode.GAME_VOICE_CHAT, routingReport = report) }

        if (report.isInCallOrRing) {
            stop()
            _state.update {
                it.copy(
                    transmissionState = TransmissionState.PAUSED_FOR_CALL,
                    errorMessage = "Transmission blocked during an active phone call."
                )
            }
            return
        }

        if (!report.canTransmitToVoiceChat) {
            // NEVER fall back silently to local speaker while claiming to transmit!
            stop()
            _state.update {
                it.copy(
                    outputMode = AudioOutputMode.GAME_VOICE_CHAT,
                    transmissionState = TransmissionState.UNAVAILABLE,
                    routingReport = report,
                    errorMessage = if (report.hasExternalUsbAudio) {
                        "USB audio detected, but Android requires a physical mixer/loopback route for voice chat. Local speaker playback is blocked in Game Voice Chat mode."
                    } else {
                        "Direct game microphone injection is unsupported on this device (root alone does not provide a virtual mic sink). Local speaker playback is blocked to avoid unintended speaker output."
                    }
                )
            }
            return
        }

        if (voice != null) {
            playVoice(
                voice = voice,
                queue = _state.value.queue.ifEmpty { listOf(voice) },
                queueIndex = _state.value.queueIndex.coerceAtLeast(0),
                isTransmission = true
            )
        }
    }

    fun stopTransmission() {
        playToken.incrementAndGet()
        releasePlayer()
        abandonAudioFocus()
        val report = AudioRoutingManager.inspect(context, _state.value.outputMode)
        _state.update {
            it.copy(
                isPlaying = false,
                isPaused = false,
                positionMs = 0L,
                routingReport = report,
                transmissionState = if (it.outputMode == AudioOutputMode.GAME_VOICE_CHAT && !report.canTransmitToVoiceChat) {
                    TransmissionState.UNAVAILABLE
                } else {
                    TransmissionState.IDLE
                },
                errorMessage = null
            )
        }
    }

    fun toggleOrPlayVoice(voice: VoiceItemEntity, queue: List<VoiceItemEntity> = listOf(voice)) {
        val s = _state.value
        if (s.currentVoice?.id == voice.id && (s.isPlaying || s.isPaused)) {
            stop()
            return
        }
        val index = queue.indexOfFirst { it.id == voice.id }.coerceAtLeast(0)
        if (s.outputMode == AudioOutputMode.GAME_VOICE_CHAT) {
            _state.update { it.copy(currentVoice = voice, queue = queue, queueIndex = index) }
            startTransmission(voice)
        } else {
            playVoice(voice, queue, index)
        }
    }

    fun playVoice(
        voice: VoiceItemEntity,
        queue: List<VoiceItemEntity> = listOf(voice),
        queueIndex: Int = 0,
        isTransmission: Boolean = false
    ) {
        val s = _state.value
        val activeMode = if (isTransmission) AudioOutputMode.GAME_VOICE_CHAT else s.outputMode
        val report = AudioRoutingManager.inspect(context, activeMode)

        // Guard 1: Refuse local speaker fallback when Game Voice Chat mode is active without hardware routing
        if (activeMode == AudioOutputMode.GAME_VOICE_CHAT && !report.canTransmitToVoiceChat) {
            releasePlayer()
            abandonAudioFocus()
            _state.update {
                it.copy(
                    currentVoice = voice,
                    isPlaying = false,
                    isPaused = false,
                    positionMs = 0L,
                    queue = queue,
                    queueIndex = queueIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0)),
                    routingReport = report,
                    transmissionState = TransmissionState.UNAVAILABLE,
                    errorMessage = "Audio routing unavailable for Game Voice Chat. Switch to Local Preview to hear this file on your speaker/headset."
                )
            }
            return
        }

        // Guard 2: Do not play over an active cellular phone call or ringtone
        if (report.isInCallOrRing) {
            releasePlayer()
            abandonAudioFocus()
            _state.update {
                it.copy(
                    currentVoice = voice,
                    isPlaying = false,
                    isPaused = false,
                    routingReport = report,
                    transmissionState = TransmissionState.PAUSED_FOR_CALL,
                    errorMessage = "Playback blocked during an active phone call or ringtone."
                )
            }
            return
        }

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
                routingReport = report,
                transmissionState = if (isTransmission) TransmissionState.ACTIVE else TransmissionState.IDLE,
                errorMessage = null
            )
        }

        val focusResult = requestAudioFocus()
        if (focusResult == AudioManager.AUDIOFOCUS_REQUEST_FAILED) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isPaused = false,
                    errorMessage = "Unable to obtain audio focus right now."
                )
            }
            return
        }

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
                    if (isCallActive()) {
                        releasePlayer()
                        abandonAudioFocus()
                        _state.update {
                            it.copy(
                                isPlaying = false,
                                isPaused = false,
                                transmissionState = TransmissionState.PAUSED_FOR_CALL,
                                errorMessage = "Playback stopped: phone call started."
                            )
                        }
                        return@setOnPreparedListener
                    }
                    synchronized(playerLock) {
                        isPrepared = true
                    }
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
                        releasePlayer()
                        abandonAudioFocus()
                        _state.update {
                            it.copy(
                                isPlaying = false,
                                isPaused = false,
                                transmissionState = TransmissionState.IDLE,
                                errorMessage = "Playback error ($what/$extra)"
                            )
                        }
                    }
                    true
                }
                prepareAsync()
            }
            synchronized(playerLock) {
                mediaPlayer = mp
            }
        } catch (e: Exception) {
            releasePlayer()
            abandonAudioFocus()
            _state.update {
                it.copy(
                    isPlaying = false,
                    isPaused = false,
                    transmissionState = TransmissionState.IDLE,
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

    fun playExplicit() {
        val s = _state.value
        val current = synchronized(playerLock) { mediaPlayer }
        val prepared = synchronized(playerLock) { isPrepared }
        if (current != null && prepared && s.isPaused) {
            if (isCallActive()) {
                _state.update {
                    it.copy(
                        transmissionState = TransmissionState.PAUSED_FOR_CALL,
                        errorMessage = "Playback blocked during an active phone call."
                    )
                }
                return
            }
            if (s.outputMode == AudioOutputMode.GAME_VOICE_CHAT && !AudioRoutingManager.inspect(context, s.outputMode).canTransmitToVoiceChat) {
                stopTransmission()
                return
            }
            runCatching {
                requestAudioFocus()
                applyVolume()
                current.start()
                _state.update { it.copy(isPlaying = true, isPaused = false, errorMessage = null) }
                startProgressPolling()
            }
            return
        }
        s.currentVoice?.let {
            playVoice(it, s.queue.ifEmpty { listOf(it) }, s.queueIndex.coerceAtLeast(0))
        }
    }

    fun pause() {
        pauseInternal()
    }

    private fun pauseInternal(
        transmissionOverride: TransmissionState? = null,
        message: String? = null
    ) {
        val current = synchronized(playerLock) { mediaPlayer } ?: return
        val prepared = synchronized(playerLock) { isPrepared }
        if (!prepared) return
        runCatching {
            if (current.isPlaying) {
                current.pause()
            }
        }
        progressJob?.cancel()
        abandonAudioFocus()
        _state.update {
            it.copy(
                isPlaying = false,
                isPaused = true,
                transmissionState = transmissionOverride ?: it.transmissionState,
                errorMessage = message ?: it.errorMessage
            )
        }
    }

    fun togglePlayPause() {
        if (_state.value.isPlaying) {
            pause()
        } else {
            playExplicit()
        }
    }

    fun stop() {
        // Bump token FIRST so any in-flight prepareAsync callback is ignored cleanly
        playToken.incrementAndGet()
        releasePlayer()
        abandonAudioFocus()
        val s = _state.value
        val report = AudioRoutingManager.inspect(context, s.outputMode)
        _state.update {
            it.copy(
                isPlaying = false,
                isPaused = false,
                positionMs = 0L,
                routingReport = report,
                transmissionState = if (it.outputMode == AudioOutputMode.GAME_VOICE_CHAT && !report.canTransmitToVoiceChat) {
                    TransmissionState.UNAVAILABLE
                } else {
                    TransmissionState.IDLE
                },
                errorMessage = null
            )
        }
    }

    fun seekTo(positionMs: Long) {
        val mp = synchronized(playerLock) { mediaPlayer } ?: return
        val prepared = synchronized(playerLock) { isPrepared }
        if (!prepared) return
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
        val prepared = synchronized(playerLock) { isPrepared }
        if (prepared) {
            synchronized(playerLock) { mediaPlayer }?.let { applySpeed(it, clamped) }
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

    /**
     * Loads metadata for the last played voice into the idle player WITHOUT auto-playing.
     */
    fun loadIdleVoice(voice: VoiceItemEntity) {
        if (_state.value.currentVoice == null) {
            _state.update {
                it.copy(
                    currentVoice = voice,
                    isPlaying = false,
                    isPaused = false,
                    positionMs = 0L,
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

        // NEVER automatically replay or advance unless the user explicitly enabled it!
        when {
            s.repeatEnabled -> {
                playVoice(finished, s.queue.ifEmpty { listOf(finished) }, s.queueIndex.coerceAtLeast(0))
            }
            s.autoPlayNext && s.queue.size > 1 && s.queueIndex < s.queue.lastIndex -> {
                val nextIdx = s.queueIndex + 1
                playVoice(s.queue[nextIdx], s.queue, nextIdx)
            }
            else -> {
                releasePlayer()
                abandonAudioFocus()
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isPaused = false,
                        positionMs = 0L,
                        transmissionState = if (it.outputMode == AudioOutputMode.GAME_VOICE_CHAT && !it.routingReport.canTransmitToVoiceChat) {
                            TransmissionState.UNAVAILABLE
                        } else {
                            TransmissionState.IDLE
                        }
                    )
                }
            }
        }
    }

    private fun isCallActive(): Boolean {
        val mode = runCatching { audioManager.mode }.getOrDefault(AudioManager.MODE_NORMAL)
        return mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_RINGTONE ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && mode == AudioManager.MODE_CALL_SCREENING)
    }

    private fun applyVolume(duckFactor: Float = 1.0f) {
        val mp = synchronized(playerLock) { mediaPlayer } ?: return
        val prepared = synchronized(playerLock) { isPrepared }
        if (!prepared) return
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

    private fun requestAudioFocus(): Int {
        return runCatching {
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
        }.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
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
                // Stop immediately if a cellular call starts even on OEM ROMs that skip focus loss
                if (_state.value.isPlaying && isCallActive()) {
                    pauseInternal(
                        transmissionOverride = TransmissionState.PAUSED_FOR_CALL,
                        message = "Paused due to incoming/active phone call"
                    )
                    break
                }
                val mp = synchronized(playerLock) { mediaPlayer }
                val prepared = synchronized(playerLock) { isPrepared }
                if (mp != null && prepared && _state.value.isPlaying) {
                    runCatching {
                        val pos = mp.currentPosition.toLong().coerceAtLeast(0L)
                        val dur = mp.duration.toLong().coerceAtLeast(_state.value.durationMs)
                        _state.update { it.copy(positionMs = pos, durationMs = dur) }
                    }
                } else {
                    break
                }
                delay(250L)
            }
        }
    }

    private fun releasePlayer() {
        progressJob?.cancel()
        progressJob = null
        synchronized(playerLock) {
            isPrepared = false
            mediaPlayer?.let { mp ->
                runCatching {
                    if (mp.isPlaying) mp.stop()
                }
                runCatching { mp.reset() }
                runCatching { mp.release() }
            }
            mediaPlayer = null
        }
    }

    fun release() {
        playToken.incrementAndGet()
        sleepTimerJob?.cancel()
        releasePlayer()
        abandonAudioFocus()
        scope.cancel()
    }
}
