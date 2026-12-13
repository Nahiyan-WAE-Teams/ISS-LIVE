package com.example

import android.content.Context
import com.example.core.logging.AndroidAppLogger
import com.example.core.logging.AppLogger
import com.example.core.network.AndroidNetworkMonitor
import com.example.core.network.NetworkMonitor
import com.example.data.preferences.DataStoreUserPreferencesRepository
import com.example.data.preferences.issPreferencesDataStore
import com.example.data.repository.DefaultStreamRepository
import com.example.data.source.DirectHlsSourceAdapter
import com.example.data.source.NasaPlusSourceAdapter
import com.example.data.source.YouTubeNewPipeSourceAdapter
import com.example.domain.repository.StreamRepository
import com.example.domain.repository.UserPreferencesRepository
import com.example.playback.api.BackendSelectionPolicy
import com.example.playback.api.RetryPolicy
import com.example.playback.libvlc.LibVlcStreamPlayer
import com.example.playback.manager.PlaybackManager
import com.example.playback.media3.Media3StreamPlayer
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val logger: AppLogger = AndroidAppLogger()

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    val networkMonitor: NetworkMonitor by lazy {
        AndroidNetworkMonitor(appContext)
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        DataStoreUserPreferencesRepository(appContext.issPreferencesDataStore)
    }

    val streamRepository: StreamRepository by lazy {
        DefaultStreamRepository(
            adapters = listOf(
                YouTubeNewPipeSourceAdapter(okHttpClient, logger),
                NasaPlusSourceAdapter(okHttpClient, logger),
                DirectHlsSourceAdapter(okHttpClient, logger)
            ),
            networkMonitor = networkMonitor
        )
    }

    val playbackManager: PlaybackManager by lazy {
        PlaybackManager(
            streamRepository = streamRepository,
            preferencesRepository = userPreferencesRepository,
            networkMonitor = networkMonitor,
            media3Player = Media3StreamPlayer(appContext, logger),
            libVlcPlayer = LibVlcStreamPlayer(appContext, logger),
            backendSelectionPolicy = BackendSelectionPolicy(),
            retryPolicy = RetryPolicy(),
            logger = logger
        )
    }
}
