package com.example.feature.live.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.network.NetworkMonitor
import com.example.domain.model.EngineType
import com.example.domain.model.PlaybackState
import com.example.domain.model.StreamSource
import com.example.domain.repository.StreamRepository
import com.example.domain.repository.UserPreferences
import com.example.playback.api.PlaybackSurfaceHost
import com.example.playback.manager.PlaybackManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LiveUiState(
    val sources: List<StreamSource> = emptyList(),
    val selectedSource: StreamSource? = null,
    val selectedSourceId: String = UserPreferences.DEFAULT_SOURCE_ID,
    val playbackState: PlaybackState = PlaybackState.Idle,
    val activeEngine: EngineType = EngineType.MEDIA3,
    val isMuted: Boolean = false,
    val isOnline: Boolean = true,
    val isRefreshingSources: Boolean = false,
    val statusNotice: String? = null
)

class LiveViewModel(
    private val streamRepository: StreamRepository,
    private val playbackManager: PlaybackManager,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    private val isRefreshing = MutableStateFlow(false)

    val surfaceHost: StateFlow<PlaybackSurfaceHost> = playbackManager.activeSurfaceHost

    val uiState: StateFlow<LiveUiState> = combine(
        streamRepository.sources,
        playbackManager.snapshot,
        networkMonitor.isOnline,
        isRefreshing
    ) { sources, snapshot, online, refreshing ->
        val selected = sources.firstOrNull { it.id == snapshot.activeSourceId } ?: sources.firstOrNull()
        LiveUiState(
            sources = sources,
            selectedSource = selected,
            selectedSourceId = selected?.id ?: snapshot.activeSourceId,
            playbackState = snapshot.playbackState,
            activeEngine = snapshot.activeEngine,
            isMuted = snapshot.isMuted,
            isOnline = online,
            isRefreshingSources = refreshing,
            statusNotice = snapshot.statusNotice
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LiveUiState()
    )

    init {
        refreshAvailability(force = false)
    }

    fun selectAndPlaySource(sourceId: String) {
        playbackManager.playSource(sourceId)
    }

    fun togglePlayPause() {
        playbackManager.togglePlayPause()
    }

    fun retry() {
        playbackManager.retry()
    }

    fun toggleMute() {
        playbackManager.toggleMute()
    }

    fun refreshAvailability(force: Boolean = true) {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            try {
                streamRepository.refreshAvailability(force = force)
            } finally {
                isRefreshing.value = false
            }
        }
    }

    class Factory(
        private val streamRepository: StreamRepository,
        private val playbackManager: PlaybackManager,
        private val networkMonitor: NetworkMonitor
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LiveViewModel(streamRepository, playbackManager, networkMonitor) as T
        }
    }
}
