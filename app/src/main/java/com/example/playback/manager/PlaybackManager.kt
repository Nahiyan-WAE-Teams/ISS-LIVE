package com.example.playback.manager

import com.example.core.logging.AppLogger
import com.example.core.network.NetworkMonitor
import com.example.domain.model.EngineType
import com.example.domain.model.PlaybackBackend
import com.example.domain.model.PlaybackError
import com.example.domain.model.PlaybackErrorType
import com.example.domain.model.PlaybackState
import com.example.domain.model.ResolvedStream
import com.example.domain.model.StreamQualityOption
import com.example.domain.repository.StreamRepository
import com.example.domain.repository.StreamResolutionResult
import com.example.domain.repository.UserPreferences
import com.example.domain.repository.UserPreferencesRepository
import com.example.playback.api.BackendSelectionPolicy
import com.example.playback.api.PlaybackSurfaceHost
import com.example.playback.api.RetryPolicy
import com.example.playback.api.StreamPlayer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlaybackSnapshot(
    val activeSourceId: String = UserPreferences.DEFAULT_SOURCE_ID,
    val playbackState: PlaybackState = PlaybackState.Idle,
    val activeEngine: EngineType = EngineType.MEDIA3,
    val isMuted: Boolean = false,
    val availableQualities: List<StreamQualityOption> = emptyList(),
    val selectedQualityId: String? = null,
    val statusNotice: String? = null
)

class PlaybackManager(
    private val streamRepository: StreamRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val networkMonitor: NetworkMonitor,
    private val media3Player: StreamPlayer,
    private val libVlcPlayer: StreamPlayer,
    private val backendSelectionPolicy: BackendSelectionPolicy = BackendSelectionPolicy(),
    private val retryPolicy: RetryPolicy = RetryPolicy(),
    private val logger: AppLogger,
    mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
) {
    private val scope = CoroutineScope(SupervisorJob() + mainDispatcher)

    private val _snapshot = MutableStateFlow(PlaybackSnapshot())
    val snapshot: StateFlow<PlaybackSnapshot> = _snapshot.asStateFlow()

    private val _activeSurfaceHost = MutableStateFlow<PlaybackSurfaceHost>(media3Player)
    val activeSurfaceHost: StateFlow<PlaybackSurfaceHost> = _activeSurfaceHost.asStateFlow()

    private var activePlayer: StreamPlayer = media3Player
    private var currentResolvedStream: ResolvedStream? = null
    private var currentPreferences: UserPreferences = UserPreferences()
    private var playJob: Job? = null
    private var engineObserverJob: Job? = null
    private var retryAttemptCount: Int = 0
    private var fallbackAttemptedForSession: Boolean = false
    private var userInitiatedPause: Boolean = false
    private var pausedOnBackground: Boolean = false
    private var isAppForegrounded: Boolean = true
    private var resumeWhenOnline: Boolean = false
    private var wasOffline: Boolean = false
    private var autoplayTriggered: Boolean = false

    init {
        observePreferences()
        observeNetwork()
        observePlayer(media3Player)
    }

    private fun observePreferences() {
        scope.launch {
            preferencesRepository.preferences.collectLatest { prefs ->
                val previousBackend = currentPreferences.playbackBackend
                val previousQuality = currentPreferences.preferredQualityId
                val validSourceId = if (streamRepository.getSourceById(prefs.selectedSourceId) != null) {
                    prefs.selectedSourceId
                } else {
                    UserPreferences.DEFAULT_SOURCE_ID
                }
                currentPreferences = prefs.copy(selectedSourceId = validSourceId)

                _snapshot.update {
                    it.copy(
                        activeSourceId = validSourceId,
                        selectedQualityId = prefs.preferredQualityId
                    )
                }

                if (previousQuality != prefs.preferredQualityId) {
                    activePlayer.selectQuality(prefs.preferredQualityId)
                }

                if (previousBackend != prefs.playbackBackend && currentResolvedStream != null) {
                    val state = _snapshot.value.playbackState
                    if (state is PlaybackState.Playing || state is PlaybackState.Buffering || state is PlaybackState.Connecting) {
                        switchEngineForCurrentStream(prefs.playbackBackend)
                    }
                }

                if (!autoplayTriggered && prefs.autoplayOnLaunch) {
                    autoplayTriggered = true
                    playSource(validSourceId)
                } else {
                    autoplayTriggered = true
                }
            }
        }
    }

    private fun observeNetwork() {
        scope.launch {
            networkMonitor.isOnline.collectLatest { online ->
                if (!online) {
                    wasOffline = true
                    val state = _snapshot.value.playbackState
                    if (state is PlaybackState.Resolving ||
                        state is PlaybackState.Connecting ||
                        state is PlaybackState.Buffering ||
                        state is PlaybackState.Reconnecting
                    ) {
                        handleNetworkDroppedWhileActive()
                    }
                } else {
                    val restoredFromOffline = wasOffline
                    wasOffline = false
                    if (restoredFromOffline) {
                        launch {
                            streamRepository.refreshAvailability(force = false)
                        }
                        val state = _snapshot.value.playbackState
                        val isOfflineFailure = state is PlaybackState.Failed &&
                            state.error.type == PlaybackErrorType.NETWORK_OFFLINE
                        if (resumeWhenOnline &&
                            isOfflineFailure &&
                            isAppForegrounded &&
                            currentPreferences.autoReconnectEnabled &&
                            !userInitiatedPause
                        ) {
                            resumeWhenOnline = false
                            playSource(
                                sourceId = _snapshot.value.activeSourceId,
                                resetRetryState = true,
                                notice = "Connection restored. Resuming stream…"
                            )
                        }
                    }
                }
            }
        }
    }

    fun playSource(
        sourceId: String,
        resetRetryState: Boolean = true,
        notice: String? = null
    ) {
        playJob?.cancel()
        if (resetRetryState) {
            retryAttemptCount = 0
            fallbackAttemptedForSession = false
        }
        userInitiatedPause = false
        pausedOnBackground = false
        resumeWhenOnline = false

        playJob = scope.launch {
            preferencesRepository.setSelectedSourceId(sourceId)
            val source = streamRepository.getSourceById(sourceId)
            val title = source?.title ?: "ISS Stream"

            if (!networkMonitor.currentOnlineStatus()) {
                wasOffline = true
                resumeWhenOnline = currentPreferences.autoReconnectEnabled
                activePlayer.stop()
                _snapshot.update {
                    it.copy(
                        activeSourceId = sourceId,
                        playbackState = PlaybackState.Failed(
                            PlaybackError(
                                type = PlaybackErrorType.NETWORK_OFFLINE,
                                message = "No internet connection. Check Wi-Fi or mobile data and retry.",
                                isRetryable = true
                            )
                        ),
                        statusNotice = null
                    )
                }
                return@launch
            }

            _snapshot.update {
                it.copy(
                    activeSourceId = sourceId,
                    playbackState = PlaybackState.Resolving(title),
                    statusNotice = notice
                )
            }

            when (val result = streamRepository.resolveStream(sourceId)) {
                is StreamResolutionResult.Success -> {
                    currentResolvedStream = result.stream
                    val prefs = preferencesRepository.preferences.first()
                    val selectedEngine = backendSelectionPolicy.selectInitialEngine(
                        stream = result.stream,
                        preference = prefs.playbackBackend
                    )
                    startWithEngine(
                        engine = selectedEngine,
                        stream = result.stream,
                        preferredQualityId = prefs.preferredQualityId
                    )
                }
                is StreamResolutionResult.Unavailable -> {
                    currentResolvedStream = null
                    activePlayer.stop()
                    _snapshot.update {
                        it.copy(
                            playbackState = PlaybackState.Unavailable(result.reason),
                            availableQualities = emptyList(),
                            statusNotice = null
                        )
                    }
                }
                is StreamResolutionResult.NetworkError -> {
                    currentResolvedStream = null
                    activePlayer.stop()
                    val error = PlaybackError(
                        type = PlaybackErrorType.NETWORK_OFFLINE,
                        message = result.message,
                        isRetryable = true
                    )
                    handlePlaybackFailure(error)
                }
            }
        }
    }

    fun togglePlayPause() {
        when (_snapshot.value.playbackState) {
            is PlaybackState.Playing,
            is PlaybackState.Buffering,
            is PlaybackState.Connecting -> {
                userInitiatedPause = true
                resumeWhenOnline = false
                activePlayer.pause()
            }
            is PlaybackState.Paused -> {
                userInitiatedPause = false
                activePlayer.resume()
            }
            is PlaybackState.Idle,
            is PlaybackState.Unavailable,
            is PlaybackState.Failed -> {
                playSource(_snapshot.value.activeSourceId)
            }
            is PlaybackState.Resolving,
            is PlaybackState.Reconnecting -> Unit
        }
    }

    fun retry() {
        playSource(_snapshot.value.activeSourceId, resetRetryState = true)
    }

    fun toggleMute() {
        val nextMuted = !_snapshot.value.isMuted
        val volume = if (nextMuted) 0f else 1f
        media3Player.setVolume(volume)
        libVlcPlayer.setVolume(volume)
        _snapshot.update { it.copy(isMuted = nextMuted) }
    }

    fun selectQuality(qualityId: String?) {
        scope.launch {
            preferencesRepository.setPreferredQualityId(qualityId)
            activePlayer.selectQuality(qualityId)
        }
    }

    fun onAppBackgrounded() {
        isAppForegrounded = false
        val state = _snapshot.value.playbackState
        if (state is PlaybackState.Playing || state is PlaybackState.Buffering || state is PlaybackState.Connecting) {
            pausedOnBackground = true
            activePlayer.pause()
        }
    }

    fun onAppForegrounded() {
        isAppForegrounded = true
        if (pausedOnBackground && !userInitiatedPause) {
            pausedOnBackground = false
            if (networkMonitor.currentOnlineStatus()) {
                activePlayer.resume()
            } else {
                handleNetworkDroppedWhileActive()
            }
            return
        }
        val state = _snapshot.value.playbackState
        val isOfflineFailure = state is PlaybackState.Failed &&
            state.error.type == PlaybackErrorType.NETWORK_OFFLINE
        if (resumeWhenOnline &&
            isOfflineFailure &&
            networkMonitor.currentOnlineStatus() &&
            currentPreferences.autoReconnectEnabled &&
            !userInitiatedPause
        ) {
            resumeWhenOnline = false
            playSource(
                sourceId = _snapshot.value.activeSourceId,
                resetRetryState = true,
                notice = "Connection restored. Resuming stream…"
            )
        }
    }

    fun release() {
        playJob?.cancel()
        engineObserverJob?.cancel()
        media3Player.release()
        libVlcPlayer.release()
        scope.cancel()
    }

    private fun switchEngineForCurrentStream(backendPreference: PlaybackBackend) {
        val stream = currentResolvedStream ?: return
        fallbackAttemptedForSession = false
        retryAttemptCount = 0
        val engine = backendSelectionPolicy.selectInitialEngine(stream, backendPreference)
        if (engine != activePlayer.engineType) {
            startWithEngine(engine, stream, currentPreferences.preferredQualityId)
        }
    }

    private fun startWithEngine(
        engine: EngineType,
        stream: ResolvedStream,
        preferredQualityId: String?
    ) {
        val targetPlayer = if (engine == EngineType.MEDIA3) media3Player else libVlcPlayer
        val otherPlayer = if (engine == EngineType.MEDIA3) libVlcPlayer else media3Player

        if (activePlayer !== targetPlayer) {
            otherPlayer.stop()
            activePlayer = targetPlayer
            _activeSurfaceHost.value = targetPlayer
            observePlayer(targetPlayer)
        }

        val volume = if (_snapshot.value.isMuted) 0f else 1f
        targetPlayer.setVolume(volume)
        _snapshot.update {
            it.copy(
                activeEngine = engine,
                playbackState = PlaybackState.Connecting(engine),
                availableQualities = stream.qualities
            )
        }
        targetPlayer.play(stream, preferredQualityId)
    }

    private fun observePlayer(player: StreamPlayer) {
        engineObserverJob?.cancel()
        engineObserverJob = scope.launch {
            launch {
                player.playbackState.collectLatest { state ->
                    if (player !== activePlayer) return@collectLatest
                    when (state) {
                        is PlaybackState.Playing -> {
                            retryAttemptCount = 0
                            _snapshot.update {
                                it.copy(
                                    playbackState = state,
                                    statusNotice = null
                                )
                            }
                        }
                        is PlaybackState.Buffering,
                        is PlaybackState.Connecting -> {
                            if (!networkMonitor.currentOnlineStatus()) {
                                handleNetworkDroppedWhileActive()
                            } else {
                                _snapshot.update { it.copy(playbackState = state) }
                            }
                        }
                        is PlaybackState.Failed -> {
                            handlePlaybackFailure(state.error)
                        }
                        is PlaybackState.Idle -> {
                            val current = _snapshot.value.playbackState
                            if (current !is PlaybackState.Failed &&
                                current !is PlaybackState.Unavailable &&
                                current !is PlaybackState.Resolving &&
                                current !is PlaybackState.Reconnecting
                            ) {
                                _snapshot.update { it.copy(playbackState = state) }
                            }
                        }
                        else -> {
                            _snapshot.update { it.copy(playbackState = state) }
                        }
                    }
                }
            }
            launch {
                player.availableQualities.collectLatest { qualities ->
                    if (player === activePlayer) {
                        _snapshot.update { it.copy(availableQualities = qualities) }
                    }
                }
            }
        }
    }

    private fun handleNetworkDroppedWhileActive() {
        playJob?.cancel()
        activePlayer.stop()
        wasOffline = true
        resumeWhenOnline = currentPreferences.autoReconnectEnabled && !userInitiatedPause
        _snapshot.update {
            it.copy(
                playbackState = PlaybackState.Failed(
                    PlaybackError(
                        type = PlaybackErrorType.NETWORK_OFFLINE,
                        message = "No internet connection. Check Wi-Fi or mobile data and retry.",
                        isRetryable = true
                    )
                ),
                statusNotice = null
            )
        }
    }

    private fun handlePlaybackFailure(error: PlaybackError) {
        if (!networkMonitor.currentOnlineStatus()) {
            handleNetworkDroppedWhileActive()
            return
        }

        val stream = currentResolvedStream
        val fallbackEngine = backendSelectionPolicy.selectFallbackEngine(
            currentEngine = activePlayer.engineType,
            preference = currentPreferences.playbackBackend,
            error = error,
            fallbackAlreadyAttempted = fallbackAttemptedForSession
        )

        if (fallbackEngine != null && stream != null) {
            logger.d(TAG, "Falling back from ${activePlayer.engineType} to $fallbackEngine")
            fallbackAttemptedForSession = true
            _snapshot.update {
                it.copy(statusNotice = "Switched to LibVLC fallback engine")
            }
            startWithEngine(fallbackEngine, stream, currentPreferences.preferredQualityId)
            return
        }

        if (currentPreferences.autoReconnectEnabled &&
            error.isRetryable &&
            retryPolicy.canRetry(retryAttemptCount)
        ) {
            val attempt = retryAttemptCount
            retryAttemptCount += 1
            val delayMs = retryPolicy.nextDelayMs(attempt)
            playJob?.cancel()
            playJob = scope.launch {
                _snapshot.update {
                    it.copy(
                        playbackState = PlaybackState.Reconnecting(
                            engine = activePlayer.engineType,
                            attempt = attempt + 1,
                            maxAttempts = retryPolicy.maxAttempts
                        ),
                        statusNotice = null
                    )
                }
                delay(delayMs)
                playSource(_snapshot.value.activeSourceId, resetRetryState = false)
            }
            return
        }

        _snapshot.update {
            it.copy(
                playbackState = PlaybackState.Failed(error),
                statusNotice = null
            )
        }
    }

    private companion object {
        const val TAG = "PlaybackManager"
    }
}
