package com.example.playback.media3

import android.content.Context
import android.view.View
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.core.logging.AppLogger
import com.example.domain.model.EngineType
import com.example.domain.model.PlaybackError
import com.example.domain.model.PlaybackErrorType
import com.example.domain.model.PlaybackState
import com.example.domain.model.ResolvedStream
import com.example.domain.model.StreamQualityOption
import com.example.playback.api.StreamPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@OptIn(UnstableApi::class)
class Media3StreamPlayer(
    private val context: Context,
    private val logger: AppLogger
) : StreamPlayer {

    override val engineType: EngineType = EngineType.MEDIA3

    private val _playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
    override val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _playbackError = MutableStateFlow<PlaybackError?>(null)
    override val playbackError: StateFlow<PlaybackError?> = _playbackError.asStateFlow()

    private val _availableQualities = MutableStateFlow<List<StreamQualityOption>>(emptyList())
    override val availableQualities: StateFlow<List<StreamQualityOption>> = _availableQualities.asStateFlow()

    private var trackSelector: DefaultTrackSelector? = null
    private var exoPlayer: ExoPlayer? = null
    private var attachedPlayerView: PlayerView? = null
    private var currentStream: ResolvedStream? = null
    private var currentVolume: Float = 1f

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val isLive = currentStream?.isLive ?: true
            when (playbackState) {
                Player.STATE_IDLE -> {
                    if (_playbackError.value == null) {
                        _playbackState.value = PlaybackState.Idle
                    }
                }
                Player.STATE_BUFFERING -> {
                    _playbackState.value = PlaybackState.Buffering(EngineType.MEDIA3, isLive)
                }
                Player.STATE_READY -> {
                    val player = exoPlayer
                    if (player != null && player.playWhenReady) {
                        _playbackState.value = PlaybackState.Playing(EngineType.MEDIA3, isLive)
                    } else {
                        _playbackState.value = PlaybackState.Paused(EngineType.MEDIA3)
                    }
                }
                Player.STATE_ENDED -> {
                    _playbackError.value = PlaybackError(
                        type = PlaybackErrorType.STREAM_INTERRUPTED,
                        message = "The live stream ended unexpectedly.",
                        isRetryable = true
                    )
                    _playbackState.value = PlaybackState.Failed(_playbackError.value!!)
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val player = exoPlayer ?: return
            if (player.playbackState == Player.STATE_READY) {
                val isLive = currentStream?.isLive ?: true
                _playbackState.value = if (isPlaying) {
                    PlaybackState.Playing(EngineType.MEDIA3, isLive)
                } else {
                    PlaybackState.Paused(EngineType.MEDIA3)
                }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            val extracted = mutableListOf<StreamQualityOption>()
            for (group in tracks.groups) {
                if (group.type == C.TRACK_TYPE_VIDEO && group.isSupported) {
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        if (format.height > 0) {
                            extracted += StreamQualityOption(
                                id = "${format.height}p",
                                label = "${format.height}p",
                                height = format.height,
                                bitrate = format.bitrate.takeIf { it > 0 }
                            )
                        }
                    }
                }
            }
            val distinctSorted = extracted
                .distinctBy { it.id }
                .sortedByDescending { it.height ?: 0 }

            if (distinctSorted.isNotEmpty()) {
                _availableQualities.value = distinctSorted
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            logger.w(TAG, "Media3 error (${error.errorCodeName}): ${error.message}")
            val mapped = mapError(error)
            _playbackError.value = mapped
            _playbackState.value = PlaybackState.Failed(mapped)
        }
    }

    override fun createSurfaceView(context: Context): View {
        val playerView = PlayerView(context).apply {
            useController = false
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            keepScreenOn = true
        }
        attachedPlayerView = playerView
        exoPlayer?.let { playerView.player = it }
        return playerView
    }

    override fun detachSurfaceView(view: View) {
        val playerView = view as? PlayerView ?: return
        playerView.player = null
        if (attachedPlayerView === playerView) {
            attachedPlayerView = null
        }
    }

    override fun play(stream: ResolvedStream, preferredQualityId: String?) {
        currentStream = stream
        _playbackError.value = null
        _availableQualities.value = stream.qualities
        _playbackState.value = PlaybackState.Connecting(EngineType.MEDIA3)

        val player = ensurePlayer(stream.headers)
        applyQualitySelection(preferredQualityId)

        val mediaItemBuilder = MediaItem.Builder()
            .setUri(stream.playbackUrl)
            .setLiveConfiguration(
                MediaItem.LiveConfiguration.Builder()
                    .setMaxPlaybackSpeed(1.02f)
                    .build()
            )

        when {
            stream.mimeType?.contains("mpegurl", ignoreCase = true) == true ||
                stream.playbackUrl.contains(".m3u8", ignoreCase = true) -> {
                mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            }
            stream.mimeType?.contains("dash", ignoreCase = true) == true ||
                stream.playbackUrl.contains(".mpd", ignoreCase = true) -> {
                mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
            }
            !stream.mimeType.isNullOrBlank() -> {
                mediaItemBuilder.setMimeType(stream.mimeType)
            }
        }

        player.volume = currentVolume
        player.setMediaItem(mediaItemBuilder.build())
        player.prepare()
        player.playWhenReady = true
        attachedPlayerView?.player = player
    }

    override fun pause() {
        exoPlayer?.pause()
    }

    override fun resume() {
        val player = exoPlayer ?: return
        if (player.playbackState == Player.STATE_IDLE && currentStream != null) {
            play(currentStream!!)
        } else {
            player.play()
        }
    }

    override fun setVolume(volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
        exoPlayer?.volume = currentVolume
    }

    override fun selectQuality(qualityId: String?) {
        applyQualitySelection(qualityId)
    }

    override fun stop() {
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        currentStream = null
        _playbackError.value = null
        _availableQualities.value = emptyList()
        _playbackState.value = PlaybackState.Idle
    }

    override fun release() {
        attachedPlayerView?.player = null
        attachedPlayerView = null
        exoPlayer?.removeListener(playerListener)
        exoPlayer?.release()
        exoPlayer = null
        trackSelector = null
        currentStream = null
        _playbackState.value = PlaybackState.Idle
    }

    private fun ensurePlayer(headers: Map<String, String>): ExoPlayer {
        exoPlayer?.let { return it }

        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(15_000)
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent("ISSLiveAndroid/1.0")
            .apply {
                if (headers.isNotEmpty()) {
                    setDefaultRequestProperties(headers)
                }
            }

        val selector = DefaultTrackSelector(context.applicationContext)
        trackSelector = selector

        return ExoPlayer.Builder(context.applicationContext)
            .setTrackSelector(selector)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .also { player ->
                player.addListener(playerListener)
                exoPlayer = player
            }
    }

    private fun applyQualitySelection(qualityId: String?) {
        val selector = trackSelector ?: return
        val maxHeight = qualityId?.filter { it.isDigit() }?.toIntOrNull()
        val builder = selector.buildUponParameters()
        if (maxHeight != null && maxHeight > 0) {
            builder.setMaxVideoSize(Int.MAX_VALUE, maxHeight)
        } else {
            builder.clearVideoSizeConstraints()
        }
        selector.setParameters(builder.build())
    }

    private fun mapError(error: PlaybackException): PlaybackError {
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> PlaybackError(
                type = PlaybackErrorType.STREAM_INTERRUPTED,
                message = "Stream connection was interrupted.",
                isRetryable = true,
                technicalSummary = error.errorCodeName
            )
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> PlaybackError(
                type = PlaybackErrorType.SOURCE_UNAVAILABLE,
                message = "This source is currently unavailable.",
                isRetryable = false,
                technicalSummary = error.errorCodeName
            )
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED -> PlaybackError(
                type = PlaybackErrorType.DECODER_OR_FORMAT,
                message = "Video format could not be decoded by Media3.",
                isRetryable = false,
                technicalSummary = error.errorCodeName
            )
            else -> PlaybackError(
                type = PlaybackErrorType.UNKNOWN,
                message = "Playback failed. Try another source or retry.",
                isRetryable = true,
                technicalSummary = error.errorCodeName
            )
        }
    }

    private companion object {
        const val TAG = "Media3Player"
    }
}
