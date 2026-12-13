package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.IssLiveTheme
import com.example.domain.repository.UserPreferences
import com.example.navigation.IssNavHost

class MainActivity : ComponentActivity() {

    private val appContainer: AppContainer
        get() = (application as IssLiveApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val preferences by appContainer.userPreferencesRepository.preferences
                .collectAsStateWithLifecycle(initialValue = UserPreferences())

            IssLiveTheme(themePreference = preferences.themePreference) {
                IssNavHost(container = appContainer)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        appContainer.playbackManager.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            appContainer.playbackManager.onAppBackgrounded()
        }
    }
}
