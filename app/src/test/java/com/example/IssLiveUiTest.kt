package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.core.designsystem.IssLiveTheme
import com.example.core.network.NetworkMonitor
import com.example.domain.model.EngineType
import com.example.domain.model.PlaybackBackend
import com.example.domain.model.PlaybackState
import com.example.domain.model.StreamAvailability
import com.example.domain.model.StreamSource
import com.example.domain.model.StreamSourceType
import com.example.domain.model.ThemePreference
import com.example.feature.live.ui.LiveScreen
import com.example.feature.live.viewmodel.LiveUiState
import com.example.feature.settings.ui.SettingsScreen
import com.example.feature.settings.viewmodel.SettingsUiState
import com.example.feature.sources.ui.SourcesScreen
import com.example.feature.sources.viewmodel.SourcesUiState
import com.example.domain.repository.UserPreferences
import com.example.playback.api.PlaybackSurfaceHost
import android.content.Context
import android.view.View
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IssLiveUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val fakeSurfaceHost = object : PlaybackSurfaceHost {
        override fun createSurfaceView(context: Context): View = View(context)
        override fun detachSurfaceView(view: View) = Unit
    }

    private val sampleSources = listOf(
        StreamSource(
            id = "nasa_iss_youtube_official",
            title = "ISS Live Earth View",
            description = "Official NASA continuous live view.",
            provider = "NASA Official",
            sourceType = StreamSourceType.YOUTUBE_LIVE,
            availability = StreamAvailability.AVAILABLE,
            pageUrl = "https://www.youtube.com/watch?v=sdqmf-ZuWJ4"
        ),
        StreamSource(
            id = "nasa_plus_official",
            title = "NASA+ Live Broadcast",
            description = "Public HLS feed check.",
            provider = "NASA+",
            sourceType = StreamSourceType.OFFICIAL_WEB_FEED,
            availability = StreamAvailability.TEMPORARILY_OFFLINE,
            pageUrl = "https://plus.nasa.gov/",
            statusNote = "No unauthenticated public HLS feed active on NASA+"
        )
    )

    @Test
    fun `live screen displays title, sources, and triggers bubble dock controls`() {
        var playClicked = false
        var muteClicked = false
        var retryClicked = false
        var fullscreenClicked = false
        var settingsClicked = false
        var selectedSourceId: String? = null

        composeRule.setContent {
            IssLiveTheme {
                LiveScreen(
                    uiState = LiveUiState(
                        sources = sampleSources,
                        selectedSource = sampleSources.first(),
                        selectedSourceId = sampleSources.first().id,
                        playbackState = PlaybackState.Idle,
                        activeEngine = EngineType.MEDIA3,
                        isMuted = false,
                        isOnline = true
                    ),
                    surfaceHost = fakeSurfaceHost,
                    onTogglePlayPause = { playClicked = true },
                    onToggleMute = { muteClicked = true },
                    onRetry = { retryClicked = true },
                    onOpenFullscreen = { fullscreenClicked = true },
                    onSelectSource = { selectedSourceId = it },
                    onOpenAllSources = {},
                    onOpenSettings = { settingsClicked = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("ISS LIVE").assertIsDisplayed()
        composeRule.onNodeWithText("Ready to observe").assertIsDisplayed()

        composeRule.onNodeWithTag("play_pause_button").performClick()
        composeRule.onNodeWithTag("mute_button").performClick()
        composeRule.onNodeWithTag("quick_retry_button").performClick()
        composeRule.onNodeWithTag("fullscreen_button").performClick()
        composeRule.onNodeWithTag("settings_button").performClick()
        composeRule.onNodeWithTag("live_scroll_list")
            .performScrollToNode(hasTestTag("source_card_nasa_plus_official"))
        composeRule.onNodeWithTag("source_card_nasa_plus_official").performClick()
        composeRule.waitForIdle()

        assertTrue(playClicked)
        assertTrue(muteClicked)
        assertTrue(retryClicked)
        assertTrue(fullscreenClicked)
        assertTrue(settingsClicked)
        assertEquals("nasa_plus_official", selectedSourceId)
    }

    @Test
    fun `sources screen shows offline note for temporarily offline source`() {
        composeRule.setContent {
            IssLiveTheme {
                SourcesScreen(
                    uiState = SourcesUiState(
                        sources = sampleSources,
                        selectedSourceId = sampleSources.first().id,
                        isOnline = true,
                        isRefreshing = false
                    ),
                    onSelectSource = {},
                    onRefresh = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Stream Sources").assertIsDisplayed()
        composeRule.onNodeWithText("No unauthenticated public HLS feed active on NASA+").assertIsDisplayed()
    }

    @Test
    fun `settings screen updates backend and theme preferences`() {
        var selectedBackend: PlaybackBackend? = null
        var selectedTheme: ThemePreference? = null

        composeRule.setContent {
            IssLiveTheme {
                SettingsScreen(
                    uiState = SettingsUiState(
                        preferences = UserPreferences()
                    ),
                    onSelectBackend = { selectedBackend = it },
                    onSelectQuality = {},
                    onSetAutoplay = {},
                    onSetAutoReconnect = {},
                    onSelectTheme = { selectedTheme = it }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("backend_option_libvlc").performClick()
        composeRule.onNodeWithTag("settings_scroll_list")
            .performScrollToNode(hasTestTag("theme_option_light"))
        composeRule.onNodeWithTag("theme_option_light").performClick()
        composeRule.waitForIdle()

        assertEquals(PlaybackBackend.LIBVLC, selectedBackend)
        assertEquals(ThemePreference.LIGHT, selectedTheme)
    }
}
