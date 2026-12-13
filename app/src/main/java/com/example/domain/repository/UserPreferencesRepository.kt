package com.example.domain.repository

import com.example.domain.model.PlaybackBackend
import com.example.domain.model.ThemePreference
import kotlinx.coroutines.flow.Flow

data class UserPreferences(
    val selectedSourceId: String = DEFAULT_SOURCE_ID,
    val playbackBackend: PlaybackBackend = PlaybackBackend.AUTO,
    val preferredQualityId: String? = null,
    val autoplayOnLaunch: Boolean = false,
    val autoReconnectEnabled: Boolean = true,
    val themePreference: ThemePreference = ThemePreference.DARK
) {
    companion object {
        const val DEFAULT_SOURCE_ID = "nasa_plus_live"
    }
}

interface UserPreferencesRepository {
    val preferences: Flow<UserPreferences>
    suspend fun setSelectedSourceId(sourceId: String)
    suspend fun setPlaybackBackend(backend: PlaybackBackend)
    suspend fun setPreferredQualityId(qualityId: String?)
    suspend fun setAutoplayOnLaunch(enabled: Boolean)
    suspend fun setAutoReconnectEnabled(enabled: Boolean)
    suspend fun setThemePreference(theme: ThemePreference)
}
