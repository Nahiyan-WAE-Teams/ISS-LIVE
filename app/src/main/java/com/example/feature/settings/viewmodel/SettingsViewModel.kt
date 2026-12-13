package com.example.feature.settings.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.model.PlaybackBackend
import com.example.domain.model.StreamQualityOption
import com.example.domain.model.ThemePreference
import com.example.domain.repository.UserPreferences
import com.example.domain.repository.UserPreferencesRepository
import com.example.playback.manager.PlaybackManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val availableQualities: List<StreamQualityOption> = emptyList()
)

class SettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val playbackManager: PlaybackManager
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferences,
        playbackManager.snapshot
    ) { prefs, snapshot ->
        SettingsUiState(
            preferences = prefs,
            availableQualities = snapshot.availableQualities
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun setPlaybackBackend(backend: PlaybackBackend) {
        viewModelScope.launch {
            preferencesRepository.setPlaybackBackend(backend)
        }
    }

    fun setPreferredQuality(qualityId: String?) {
        playbackManager.selectQuality(qualityId)
    }

    fun setAutoplayOnLaunch(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoplayOnLaunch(enabled)
        }
    }

    fun setAutoReconnectEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoReconnectEnabled(enabled)
        }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch {
            preferencesRepository.setThemePreference(theme)
        }
    }

    class Factory(
        private val preferencesRepository: UserPreferencesRepository,
        private val playbackManager: PlaybackManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(preferencesRepository, playbackManager) as T
        }
    }
}
