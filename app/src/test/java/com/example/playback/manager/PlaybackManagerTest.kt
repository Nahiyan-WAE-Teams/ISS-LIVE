package com.example.playback.manager

import android.content.Context
import android.view.View
import com.example.core.logging.AppLogger
import com.example.core.network.NetworkMonitor
import com.example.domain.model.EngineType
import com.example.domain.model.PlaybackBackend
import com.example.domain.model.PlaybackError
import com.example.domain.model.PlaybackErrorType
import com.example.domain.model.PlaybackState
import com.example.domain.model.ResolvedStream
import com.example.domain.model.StreamAvailability
import com.example.domain.model.StreamQualityOption
import com.example.domain.model.StreamSource
import com.example.domain.model.StreamSourceType
import com.example.domain.model.ThemePreference
import com.example.domain.repository.StreamRepository
import com.example.domain.repository.StreamResolutionResult
import com.example.domain.repository.UserPreferences
import com.example.domain.repository.UserPreferencesRepository
import com.example.playback.api.BackendSelectionPolicy
import com.example.playback.api.RetryPolicy
import com.example.playback.api.StreamPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackManagerTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeStreamPlayer(override val engineType: EngineType) : StreamPlayer {
        private val _playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
        override val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()
        private val _playbackError = MutableStateFlow<PlaybackError?>(null)
        override val playbackError: StateFlow<PlaybackError?> = _playbackError.asStateFlow()
        private val _availableQualities = MutableStateFlow<List<StreamQualityOption>>(emptyList())
        override val availableQualities: StateFlow<List<StreamQualityOption>> = _availableQualities.asStateFlow()

        var playCalls = 0
        var pauseCalls = 0
        var resumeCalls = 0
        var stopCalls = 0
        var failNextPlayWith: PlaybackError? = null

        override fun createSurfaceView(context: Context): View = View(context)
        override fun detachSurfaceView(view: View) = Unit

        override fun play(stream: ResolvedStream, preferredQualityId: String?) {
            playCalls++
            val err = failNextPlayWith
            if (err != null) {
                failNextPlayWith = null
                _playbackError.value = err
                _playbackState.value = PlaybackState.Failed(err)
            } else {
                _playbackError.value = null
                _playbackState.value = PlaybackState.Playing(engineType, isLive = true)
            }
        }

        override fun pause() {
            pauseCalls++
            _playbackState.value = PlaybackState.Paused(engineType)
        }

        override fun resume() {
            resumeCalls++
            _playbackState.value = PlaybackState.Playing(engineType, isLive = true)
        }

        override fun setVolume(volume: Float) = Unit
        override fun selectQuality(qualityId: String?) = Unit

        override fun stop() {
            stopCalls++
            _playbackState.value = PlaybackState.Idle
        }

        fun simulateBuffering() {
            _playbackState.value = PlaybackState.Buffering(engineType)
        }

        override fun release() = Unit
    }

    private class FakePreferencesRepo : UserPreferencesRepository {
        private val _prefs = MutableStateFlow(UserPreferences())
        override val preferences: Flow<UserPreferences> = _prefs.asStateFlow()
        override suspend fun setSelectedSourceId(sourceId: String) {
            _prefs.update { it.copy(selectedSourceId = sourceId) }
        }
        override suspend fun setPlaybackBackend(backend: PlaybackBackend) {
            _prefs.update { it.copy(playbackBackend = backend) }
        }
        override suspend fun setPreferredQualityId(qualityId: String?) {
            _prefs.update { it.copy(preferredQualityId = qualityId) }
        }
        override suspend fun setAutoplayOnLaunch(enabled: Boolean) {
            _prefs.update { it.copy(autoplayOnLaunch = enabled) }
        }
        override suspend fun setAutoReconnectEnabled(enabled: Boolean) {
            _prefs.update { it.copy(autoReconnectEnabled = enabled) }
        }
        override suspend fun setThemePreference(theme: ThemePreference) {
            _prefs.update { it.copy(themePreference = theme) }
        }
    }

    private class FakeStreamRepo : StreamRepository {
        private val list = listOf(
            StreamSource(
                id = UserPreferences.DEFAULT_SOURCE_ID,
                title = "ISS Live Earth View",
                description = null,
                provider = "NASA Official",
                sourceType = StreamSourceType.YOUTUBE_LIVE,
                availability = StreamAvailability.AVAILABLE,
                pageUrl = "https://www.youtube.com/watch?v=sdqmf-ZuWJ4"
            )
        )
        override val sources: StateFlow<List<StreamSource>> = MutableStateFlow(list)
        override suspend fun refreshAvailability(force: Boolean) = Unit
        override fun getSourceById(sourceId: String) = list.firstOrNull { it.id == sourceId }
        override suspend fun resolveStream(sourceId: String): StreamResolutionResult {
            return StreamResolutionResult.Success(
                ResolvedStream(
                    sourceId = sourceId,
                    playbackUrl = "https://example.com/iss.m3u8",
                    mimeType = "application/x-mpegURL",
                    preferredBackend = EngineType.MEDIA3
                )
            )
        }
    }

    private class FakeNetworkMonitor(initial: Boolean = true) : NetworkMonitor {
        private val state = MutableStateFlow(initial)
        override val isOnline: StateFlow<Boolean> = state
        override fun currentOnlineStatus(): Boolean = state.value
        fun setOnline(online: Boolean) {
            state.value = online
        }
    }

    private val noOpLogger = object : AppLogger {
        override fun d(tag: String, message: String) = Unit
        override fun w(tag: String, message: String, throwable: Throwable?) = Unit
        override fun e(tag: String, message: String, throwable: Throwable?) = Unit
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `falls back from Media3 to LibVLC preserving active source`() = runTest(testDispatcher) {
        val media3 = FakeStreamPlayer(EngineType.MEDIA3).apply {
            failNextPlayWith = PlaybackError(
                type = PlaybackErrorType.DECODER_OR_FORMAT,
                message = "Format error",
                isRetryable = false
            )
        }
        val libVlc = FakeStreamPlayer(EngineType.LIBVLC)
        val manager = PlaybackManager(
            streamRepository = FakeStreamRepo(),
            preferencesRepository = FakePreferencesRepo(),
            networkMonitor = FakeNetworkMonitor(true),
            media3Player = media3,
            libVlcPlayer = libVlc,
            backendSelectionPolicy = BackendSelectionPolicy(),
            retryPolicy = RetryPolicy(maxAttempts = 2),
            logger = noOpLogger,
            mainDispatcher = testDispatcher
        )

        manager.playSource(UserPreferences.DEFAULT_SOURCE_ID)
        advanceUntilIdle()

        val snapshot = manager.snapshot.value
        assertEquals(EngineType.LIBVLC, snapshot.activeEngine)
        assertTrue(snapshot.playbackState is PlaybackState.Playing)
        assertEquals(1, media3.playCalls)
        assertEquals(1, libVlc.playCalls)
        manager.release()
    }

    @Test
    fun `background pauses active playback and foreground resumes`() = runTest(testDispatcher) {
        val media3 = FakeStreamPlayer(EngineType.MEDIA3)
        val libVlc = FakeStreamPlayer(EngineType.LIBVLC)
        val manager = PlaybackManager(
            streamRepository = FakeStreamRepo(),
            preferencesRepository = FakePreferencesRepo(),
            networkMonitor = FakeNetworkMonitor(true),
            media3Player = media3,
            libVlcPlayer = libVlc,
            logger = noOpLogger,
            mainDispatcher = testDispatcher
        )

        manager.playSource(UserPreferences.DEFAULT_SOURCE_ID)
        advanceUntilIdle()
        assertTrue(manager.snapshot.value.playbackState is PlaybackState.Playing)

        manager.onAppBackgrounded()
        advanceUntilIdle()
        assertTrue(manager.snapshot.value.playbackState is PlaybackState.Paused)
        assertEquals(1, media3.pauseCalls)

        manager.onAppForegrounded()
        advanceUntilIdle()
        assertTrue(manager.snapshot.value.playbackState is PlaybackState.Playing)
        assertEquals(1, media3.resumeCalls)
        manager.release()
    }

    @Test
    fun `obsolete persisted source id falls back to default source`() = runTest(testDispatcher) {
        val prefsRepo = FakePreferencesRepo().apply {
            setSelectedSourceId("legacy_removed_source")
        }
        val manager = PlaybackManager(
            streamRepository = FakeStreamRepo(),
            preferencesRepository = prefsRepo,
            networkMonitor = FakeNetworkMonitor(true),
            media3Player = FakeStreamPlayer(EngineType.MEDIA3),
            libVlcPlayer = FakeStreamPlayer(EngineType.LIBVLC),
            logger = noOpLogger,
            mainDispatcher = testDispatcher
        )

        advanceUntilIdle()
        assertEquals(UserPreferences.DEFAULT_SOURCE_ID, manager.snapshot.value.activeSourceId)
        manager.release()
    }

    @Test
    fun `auto resumes stream when network drops during buffering and returns`() = runTest(testDispatcher) {
        val media3 = FakeStreamPlayer(EngineType.MEDIA3)
        val networkMonitor = FakeNetworkMonitor(true)
        val manager = PlaybackManager(
            streamRepository = FakeStreamRepo(),
            preferencesRepository = FakePreferencesRepo(),
            networkMonitor = networkMonitor,
            media3Player = media3,
            libVlcPlayer = FakeStreamPlayer(EngineType.LIBVLC),
            logger = noOpLogger,
            mainDispatcher = testDispatcher
        )

        manager.playSource(UserPreferences.DEFAULT_SOURCE_ID)
        advanceUntilIdle()
        assertEquals(1, media3.playCalls)
        assertTrue(manager.snapshot.value.playbackState is PlaybackState.Playing)

        // Drop network and drain buffer into Buffering
        networkMonitor.setOnline(false)
        media3.simulateBuffering()
        advanceUntilIdle()

        val failedState = manager.snapshot.value.playbackState as PlaybackState.Failed
        assertEquals(PlaybackErrorType.NETWORK_OFFLINE, failedState.error.type)

        // Restore network -> should auto-resume playback
        networkMonitor.setOnline(true)
        advanceUntilIdle()

        assertEquals(2, media3.playCalls)
        assertTrue(manager.snapshot.value.playbackState is PlaybackState.Playing)
        manager.release()
    }

    @Test
    fun `does not auto resume when idle or when auto reconnect is disabled`() = runTest(testDispatcher) {
        val media3 = FakeStreamPlayer(EngineType.MEDIA3)
        val networkMonitor = FakeNetworkMonitor(true)
        val prefsRepo = FakePreferencesRepo().apply {
            setAutoReconnectEnabled(false)
        }
        val manager = PlaybackManager(
            streamRepository = FakeStreamRepo(),
            preferencesRepository = prefsRepo,
            networkMonitor = networkMonitor,
            media3Player = media3,
            libVlcPlayer = FakeStreamPlayer(EngineType.LIBVLC),
            logger = noOpLogger,
            mainDispatcher = testDispatcher
        )

        advanceUntilIdle()
        networkMonitor.setOnline(false)
        advanceUntilIdle()
        networkMonitor.setOnline(true)
        advanceUntilIdle()

        assertEquals(0, media3.playCalls)

        // Start playback, then drop while autoReconnectEnabled = false
        manager.playSource(UserPreferences.DEFAULT_SOURCE_ID)
        advanceUntilIdle()
        networkMonitor.setOnline(false)
        media3.simulateBuffering()
        advanceUntilIdle()
        assertTrue(manager.snapshot.value.playbackState is PlaybackState.Failed)

        networkMonitor.setOnline(true)
        advanceUntilIdle()
        assertEquals(1, media3.playCalls)
        manager.release()
    }

    @Test
    fun `resumes when returning to foreground after network was restored`() = runTest(testDispatcher) {
        val media3 = FakeStreamPlayer(EngineType.MEDIA3)
        val networkMonitor = FakeNetworkMonitor(true)
        val manager = PlaybackManager(
            streamRepository = FakeStreamRepo(),
            preferencesRepository = FakePreferencesRepo(),
            networkMonitor = networkMonitor,
            media3Player = media3,
            libVlcPlayer = FakeStreamPlayer(EngineType.LIBVLC),
            logger = noOpLogger,
            mainDispatcher = testDispatcher
        )

        manager.playSource(UserPreferences.DEFAULT_SOURCE_ID)
        advanceUntilIdle()

        networkMonitor.setOnline(false)
        media3.simulateBuffering()
        advanceUntilIdle()
        assertTrue(manager.snapshot.value.playbackState is PlaybackState.Failed)

        // User backgrounds app to re-enable Wi-Fi, then returns to foreground
        manager.onAppBackgrounded()
        networkMonitor.setOnline(true)
        advanceUntilIdle()
        assertEquals(1, media3.playCalls)

        manager.onAppForegrounded()
        advanceUntilIdle()
        assertEquals(2, media3.playCalls)
        assertTrue(manager.snapshot.value.playbackState is PlaybackState.Playing)
        manager.release()
    }
}
