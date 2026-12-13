package com.example.feature.sources.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.network.NetworkMonitor
import com.example.domain.model.StreamSource
import com.example.domain.repository.StreamRepository
import com.example.domain.repository.UserPreferences
import com.example.playback.manager.PlaybackManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SourcesUiState(
    val sources: List<StreamSource> = emptyList(),
    val selectedSourceId: String = UserPreferences.DEFAULT_SOURCE_ID,
    val isOnline: Boolean = true,
    val isRefreshing: Boolean = false
)

class SourcesViewModel(
    private val streamRepository: StreamRepository,
    private val playbackManager: PlaybackManager,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    private val isRefreshing = MutableStateFlow(false)

    val uiState: StateFlow<SourcesUiState> = combine(
        streamRepository.sources,
        playbackManager.snapshot,
        networkMonitor.isOnline,
        isRefreshing
    ) { sources, snapshot, online, refreshing ->
        SourcesUiState(
            sources = sources,
            selectedSourceId = snapshot.activeSourceId,
            isOnline = online,
            isRefreshing = refreshing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SourcesUiState()
    )

    fun selectSource(sourceId: String) {
        playbackManager.playSource(sourceId)
    }

    fun refreshSources() {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            try {
                streamRepository.refreshAvailability(force = true)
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
            return SourcesViewModel(streamRepository, playbackManager, networkMonitor) as T
        }
    }
}
