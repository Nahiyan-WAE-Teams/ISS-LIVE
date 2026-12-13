package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.PlaybackBackend
import com.example.domain.model.ThemePreference
import com.example.domain.repository.UserPreferences
import com.example.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.issPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "iss_live_preferences"
)

class DataStoreUserPreferencesRepository(
    private val dataStore: DataStore<Preferences>
) : UserPreferencesRepository {

    private object Keys {
        val SELECTED_SOURCE_ID = stringPreferencesKey("selected_source_id")
        val PLAYBACK_BACKEND = stringPreferencesKey("playback_backend")
        val PREFERRED_QUALITY_ID = stringPreferencesKey("preferred_quality_id")
        val AUTOPLAY_ON_LAUNCH = booleanPreferencesKey("autoplay_on_launch")
        val AUTO_RECONNECT_ENABLED = booleanPreferencesKey("auto_reconnect_enabled")
        val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
    }

    override val preferences: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserPreferences(
                selectedSourceId = prefs[Keys.SELECTED_SOURCE_ID]
                    ?: UserPreferences.DEFAULT_SOURCE_ID,
                playbackBackend = prefs[Keys.PLAYBACK_BACKEND]
                    ?.let { raw -> PlaybackBackend.entries.firstOrNull { it.name == raw } }
                    ?: PlaybackBackend.AUTO,
                preferredQualityId = prefs[Keys.PREFERRED_QUALITY_ID],
                autoplayOnLaunch = prefs[Keys.AUTOPLAY_ON_LAUNCH] ?: false,
                autoReconnectEnabled = prefs[Keys.AUTO_RECONNECT_ENABLED] ?: true,
                themePreference = prefs[Keys.THEME_PREFERENCE]
                    ?.let { raw -> ThemePreference.entries.firstOrNull { it.name == raw } }
                    ?: ThemePreference.DARK
            )
        }

    override suspend fun setSelectedSourceId(sourceId: String) {
        dataStore.edit { prefs ->
            prefs[Keys.SELECTED_SOURCE_ID] = sourceId
        }
    }

    override suspend fun setPlaybackBackend(backend: PlaybackBackend) {
        dataStore.edit { prefs ->
            prefs[Keys.PLAYBACK_BACKEND] = backend.name
        }
    }

    override suspend fun setPreferredQualityId(qualityId: String?) {
        dataStore.edit { prefs ->
            if (qualityId == null) {
                prefs.remove(Keys.PREFERRED_QUALITY_ID)
            } else {
                prefs[Keys.PREFERRED_QUALITY_ID] = qualityId
            }
        }
    }

    override suspend fun setAutoplayOnLaunch(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTOPLAY_ON_LAUNCH] = enabled
        }
    }

    override suspend fun setAutoReconnectEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTO_RECONNECT_ENABLED] = enabled
        }
    }

    override suspend fun setThemePreference(theme: ThemePreference) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_PREFERENCE] = theme.name
        }
    }
}
