package com.example.player

import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.local.AppPreferences
import com.example.data.model.AudioQuality
import com.example.data.model.PlayableTrack
import com.example.data.model.RepeatModeOption
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val currentTrack: PlayableTrack? = null,
    val queue: List<PlayableTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val volume: Float = 1.0f,
    val sleepTimerRemainingSec: Int? = null,
    val crossfadeSeconds: Int = 3,
    val gaplessEnabled: Boolean = true,
    val streamingQuality: AudioQuality = AudioQuality.HIGH,
    val dataSaver: Boolean = false,
    val networkError: String? = null,
    val isOnlineAvailable: Boolean = true
)

class PlaybackController(
    context: Context,
    private val preferences: AppPreferences,
    private val onTrackStarted: (PlayableTrack) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var pendingQueue: List<PlayableTrack>? = null
    private var pendingStartIndex: Int = 0
    private var pendingStartPositionMs: Long = 0L
    private var pendingAutoPlay: Boolean = false
    private var needsRecoveryOnNetwork: Boolean = false

    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var hasRestoredSession: Boolean = false

    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            scope.launch {
                _state.update { it.copy(isOnlineAvailable = true) }
                if (needsRecoveryOnNetwork) {
                    val controller = mediaController
                    val track = _state.value.currentTrack
                    if (controller != null && track != null && !track.isLocalDeviceFile && !track.isDownloaded) {
                        needsRecoveryOnNetwork = false
                        val resumePos = _state.value.positionMs
                        _state.update { it.copy(networkError = null, isBuffering = true) }
                        controller.seekTo(resumePos)
                        controller.prepare()
                        controller.play()
                    }
                }
            }
        }

        override fun onLost(network: Network) {
            scope.launch {
                _state.update { it.copy(isOnlineAvailable = checkIsOnline()) }
            }
        }
    }

    init {
        _state.update { it.copy(isOnlineAvailable = checkIsOnline()) }
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager?.registerNetworkCallback(request, networkCallback)
        }
        connectToService()
        observeSettings()
    }

    private fun observeSettings() {
        scope.launch {
            preferences.settingsFlow.collect { prefs ->
                AudioEffectsBridge.updateSettings(
                    enabled = prefs.eqEnabled,
                    bands = prefs.eqBandLevels,
                    bass = prefs.bassBoostStrength
                )
                _state.update {
                    it.copy(
                        shuffleEnabled = prefs.shuffleEnabled,
                        repeatMode = prefs.repeatMode,
                        volume = prefs.volume,
                        crossfadeSeconds = prefs.crossfadeSeconds,
                        gaplessEnabled = prefs.gaplessPlayback,
                        streamingQuality = prefs.streamingQuality,
                        dataSaver = prefs.dataSaver
                    )
                }
                mediaController?.let { c ->
                    c.shuffleModeEnabled = prefs.shuffleEnabled
                    c.repeatMode = prefs.repeatMode.toPlayerRepeatMode()
                    c.volume = prefs.volume
                    c.trackSelectionParameters = c.trackSelectionParameters.buildUpon()
                        .setMaxAudioBitrate(
                            if (prefs.dataSaver) AudioQuality.DATA_SAVER.maxBitrateBps
                            else prefs.streamingQuality.maxBitrateBps
                        )
                        .build()
                }
            }
        }
    }

    private fun connectToService() {
        val sessionToken = SessionToken(
            appContext,
            ComponentName(appContext, BhageshPlaybackService::class.java)
        )
        val future = MediaController.Builder(appContext, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    attachPlayerListener(controller)
                    applyInitialPrefsToController(controller)
                    pendingQueue?.let { q ->
                        pendingQueue = null
                        loadQueueIntoPlayer(
                            controller = controller,
                            tracks = q,
                            startIndex = pendingStartIndex,
                            startPosMs = pendingStartPositionMs,
                            autoPlay = pendingAutoPlay
                        )
                    }
                    startProgressPolling()
                }.onFailure {
                    Log.e("PlaybackController", "Failed connecting to MediaSessionService", it)
                }
            },
            ContextCompat.getMainExecutor(appContext)
        )
    }

    private fun applyInitialPrefsToController(controller: MediaController) {
        val st = _state.value
        controller.shuffleModeEnabled = st.shuffleEnabled
        controller.repeatMode = st.repeatMode.toPlayerRepeatMode()
        controller.volume = st.volume
    }

    private fun attachPlayerListener(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
                if (!isPlaying) {
                    persistCurrentPosition()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val buffering = playbackState == Player.STATE_BUFFERING
                _state.update {
                    it.copy(
                        isBuffering = buffering,
                        durationMs = controller.duration.coerceAtLeast(0L)
                            .takeIf { d -> d > 0L } ?: (it.currentTrack?.durationMs ?: 0L)
                    )
                }
                if (playbackState == Player.STATE_READY) {
                    needsRecoveryOnNetwork = false
                    _state.update { it.copy(networkError = null) }
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val idx = controller.currentMediaItemIndex
                val queue = _state.value.queue
                val track = queue.getOrNull(idx)
                if (track != null) {
                    _state.update {
                        it.copy(
                            currentTrack = track,
                            currentIndex = idx,
                            positionMs = 0L,
                            durationMs = controller.duration.takeIf { d -> d > 0L } ?: track.durationMs
                        )
                    }
                    onTrackStarted(track)
                    persistCurrentPosition()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val track = _state.value.currentTrack
                val offline = !checkIsOnline()
                val isStream = track != null && !track.isDownloaded && !track.isLocalDeviceFile
                if (isStream) {
                    needsRecoveryOnNetwork = true
                }
                val msg = when {
                    offline && isStream -> "Offline: Waiting for network to resume \"${track?.title}\"..."
                    isStream -> "Streaming interrupted (${error.errorCodeName}). Will auto-resume when connection stabilizes."
                    else -> "Unable to play audio file: ${error.localizedMessage ?: "Unsupported format"}"
                }
                _state.update { it.copy(isBuffering = false, isPlaying = false, networkError = msg) }
            }
        })
    }

    fun restoreLastSessionIfNeeded(catalog: List<PlayableTrack>) {
        if (hasRestoredSession || _state.value.currentTrack != null || catalog.isEmpty()) return
        hasRestoredSession = true
        scope.launch {
            val prefs = preferences.settingsFlow.first()
            val savedIdx = catalog.indexOfFirst { it.id == prefs.lastSongId }.takeIf { it >= 0 } ?: 0
            val savedPos = if (catalog.getOrNull(savedIdx)?.id == prefs.lastSongId) prefs.lastPositionMs else 0L
            val track = catalog[savedIdx]
            _state.update {
                it.copy(
                    queue = catalog,
                    currentIndex = savedIdx,
                    currentTrack = track,
                    positionMs = savedPos,
                    durationMs = track.durationMs
                )
            }
            val controller = mediaController
            if (controller != null) {
                loadQueueIntoPlayer(controller, catalog, savedIdx, savedPos, autoPlay = false)
            } else {
                pendingQueue = catalog
                pendingStartIndex = savedIdx
                pendingStartPositionMs = savedPos
                pendingAutoPlay = false
            }
        }
    }

    fun playQueue(tracks: List<PlayableTrack>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        val track = tracks[safeIdx]
        needsRecoveryOnNetwork = false
        _state.update {
            it.copy(
                queue = tracks,
                currentIndex = safeIdx,
                currentTrack = track,
                positionMs = 0L,
                durationMs = track.durationMs,
                networkError = null,
                isBuffering = true
            )
        }
        onTrackStarted(track)
        val controller = mediaController
        if (controller != null) {
            loadQueueIntoPlayer(controller, tracks, safeIdx, 0L, autoPlay = true)
        } else {
            pendingQueue = tracks
            pendingStartIndex = safeIdx
            pendingStartPositionMs = 0L
            pendingAutoPlay = true
        }
    }

    private fun loadQueueIntoPlayer(
        controller: MediaController,
        tracks: List<PlayableTrack>,
        startIndex: Int,
        startPosMs: Long,
        autoPlay: Boolean
    ) {
        val mediaItems = tracks.map { track ->
            val metadata = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artistName)
                .setAlbumTitle(track.albumName)
                .setExtras(Bundle().apply { putString("track_id", track.id) })
                .build()
            MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(Uri.parse(track.playbackUri))
                .setMediaMetadata(metadata)
                .build()
        }
        controller.setMediaItems(mediaItems, startIndex, startPosMs)
        controller.prepare()
        if (autoPlay) {
            controller.play()
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
            persistCurrentPosition()
        } else {
            if (controller.playbackState == Player.STATE_IDLE) {
                controller.prepare()
            }
            controller.play()
        }
    }

    fun pause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
            persistCurrentPosition()
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        _state.update { it.copy(positionMs = clamped) }
        mediaController?.seekTo(clamped)
        persistCurrentPosition()
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
            controller.play()
        } else if (_state.value.queue.isNotEmpty()) {
            controller.seekTo(0, 0L)
            controller.play()
        }
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3000L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
            controller.play()
        }
    }

    fun retryPlayback() {
        val controller = mediaController ?: return
        _state.update { it.copy(networkError = null, isBuffering = true) }
        controller.prepare()
        controller.play()
    }

    fun toggleShuffle() {
        val next = !_state.value.shuffleEnabled
        scope.launch { preferences.setShuffleEnabled(next) }
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            RepeatModeOption.OFF -> RepeatModeOption.ALL
            RepeatModeOption.ALL -> RepeatModeOption.ONE
            RepeatModeOption.ONE -> RepeatModeOption.OFF
        }
        scope.launch { preferences.setRepeatMode(next) }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        mediaController?.volume = clamped
        scope.launch { preferences.setVolume(clamped) }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingSec = null) }
            return
        }
        sleepTimerJob = scope.launch {
            var remaining = minutes * 60
            while (remaining > 0 && isActive) {
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
                delay(1000L)
                remaining--
            }
            if (isActive) {
                _state.update { it.copy(sleepTimerRemainingSec = null) }
                mediaController?.pause()
                persistCurrentPosition()
            }
        }
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = scope.launch {
            var tick = 0
            while (isActive) {
                val controller = mediaController
                if (controller != null && controller.isPlaying) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0L }
                        ?: (_state.value.currentTrack?.durationMs ?: 0L)
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }

                    // Software Crossfade gain envelope near end of track
                    val crossfadeMs = _state.value.crossfadeSeconds * 1000L
                    if (crossfadeMs > 0L && dur > crossfadeMs * 2 && controller.hasNextMediaItem()) {
                        val remaining = dur - pos
                        if (remaining in 1..crossfadeMs) {
                            val ratio = (remaining.toFloat() / crossfadeMs.toFloat()).coerceIn(0.15f, 1f)
                            controller.volume = _state.value.volume * ratio
                        } else if (pos < crossfadeMs && pos > 100L) {
                            val ratio = (pos.toFloat() / crossfadeMs.toFloat()).coerceIn(0.25f, 1f)
                            controller.volume = _state.value.volume * ratio
                        } else {
                            controller.volume = _state.value.volume
                        }
                    }

                    tick++
                    if (tick % 10 == 0) {
                        persistCurrentPosition()
                    }
                }
                delay(500L)
            }
        }
    }

    private fun persistCurrentPosition() {
        val track = _state.value.currentTrack ?: return
        val pos = mediaController?.currentPosition ?: _state.value.positionMs
        scope.launch {
            preferences.savePlaybackPosition(track.id, pos)
        }
    }

    private fun checkIsOnline(): Boolean {
        val cm = connectivityManager ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun RepeatModeOption.toPlayerRepeatMode(): Int = when (this) {
        RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
        RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
        RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
    }

    fun release() {
        persistCurrentPosition()
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
        controllerFuture?.let { MediaController.releaseFuture(it) }
        mediaController = null
    }
}
