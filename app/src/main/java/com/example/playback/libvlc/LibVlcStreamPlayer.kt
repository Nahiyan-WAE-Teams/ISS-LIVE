package com.example.playback.libvlc

import android.content.Context
import android.net.Uri
import android.view.View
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
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

class LibVlcStreamPlayer(
    private val context: Context,
    private val logger: AppLogger
) : StreamPlayer {

    override val engineType: EngineType = EngineType.LIBVLC

    private val _playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
    override val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _playbackError = MutableStateFlow<PlaybackError?>(null)
    override val playbackError: StateFlow<PlaybackError?> = _playbackError.asStateFlow()

    private val _availableQualities = MutableStateFlow<List<StreamQualityOption>>(emptyList())
    override val availableQualities: StateFlow<List<StreamQualityOption>> = _availableQualities.asStateFlow()

    private var libVlc: LibVLC? = null
    private var mediaPlayer: MediaPlayer? = null
    private var attachedLayout: VLCVideoLayout? = null
    private var currentStream: ResolvedStream? = null
    private var currentVolume: Float = 1f

    private val eventListener = MediaPlayer.EventListener { event ->
        val isLive = currentStream?.isLive ?: true
        when (event.type) {
            MediaPlayer.Event.Opening -> {
                _playbackState.value = PlaybackState.Connecting(EngineType.LIBVLC)
            }
            MediaPlayer.Event.Buffering -> {
                if (event.buffering < 100f) {
                    _playbackState.value = PlaybackState.Buffering(EngineType.LIBVLC, isLive)
                } else if (mediaPlayer?.isPlaying == true) {
                    _playbackState.value = PlaybackState.Playing(EngineType.LIBVLC, isLive)
                }
            }
            MediaPlayer.Event.Playing -> {
                _playbackState.value = PlaybackState.Playing(EngineType.LIBVLC, isLive)
            }
            MediaPlayer.Event.Paused -> {
                _playbackState.value = PlaybackState.Paused(EngineType.LIBVLC)
            }
            MediaPlayer.Event.EncounteredError -> {
                logger.w(TAG, "LibVLC encountered playback error")
                val err = PlaybackError(
                    type = PlaybackErrorType.STREAM_INTERRUPTED,
                    message = "LibVLC could not play this stream.",
                    isRetryable = true,
                    technicalSummary = "LIBVLC_ENCOUNTERED_ERROR"
                )
                _playbackError.value = err
                _playbackState.value = PlaybackState.Failed(err)
            }
            MediaPlayer.Event.EndReached -> {
                if (currentStream != null && _playbackError.value == null) {
                    val err = PlaybackError(
                        type = PlaybackErrorType.STREAM_INTERRUPTED,
                        message = "The live stream ended unexpectedly.",
                        isRetryable = true,
                        technicalSummary = "LIBVLC_END_REACHED"
                    )
                    _playbackError.value = err
                    _playbackState.value = PlaybackState.Failed(err)
                }
            }
        }
    }

    override fun createSurfaceView(context: Context): View {
        val layout = VLCVideoLayout(context).apply {
            keepScreenOn = true
        }
        attachedLayout = layout
        try {
            val player = mediaPlayer
            if (player != null) {
                player.detachViews()
                player.attachViews(layout, null, false, false)
            }
        } catch (t: Throwable) {
            logger.w(TAG, "Unable to attach LibVLC video layout", t)
        }
        return layout
    }

    override fun detachSurfaceView(view: View) {
        if (attachedLayout === view) {
            try {
                mediaPlayer?.detachViews()
            } catch (_: Throwable) {
            }
            attachedLayout = null
        }
    }

    override fun play(stream: ResolvedStream, preferredQualityId: String?) {
        currentStream = stream
        _playbackError.value = null
        _availableQualities.value = stream.qualities
        _playbackState.value = PlaybackState.Connecting(EngineType.LIBVLC)

        try {
            val vlc = ensureLibVlc()
            val player = ensureMediaPlayer(vlc)
            attachedLayout?.let { layout ->
                player.detachViews()
                player.attachViews(layout, null, false, false)
            }

            val media = Media(vlc, Uri.parse(stream.playbackUrl)).apply {
                addOption(":network-caching=2000")
                addOption(":live-caching=2000")
                addOption(":http-reconnect")
            }
            player.media = media
            media.release()

            player.volume = (currentVolume * 100).toInt().coerceIn(0, 100)
            player.play()
        } catch (t: Throwable) {
            logger.e(TAG, "LibVLC initialization or play failed", t)
            val err = PlaybackError(
                type = PlaybackErrorType.DECODER_OR_FORMAT,
                message = "LibVLC engine is unavailable on this device.",
                isRetryable = false,
                technicalSummary = t::class.simpleName
            )
            _playbackError.value = err
            _playbackState.value = PlaybackState.Failed(err)
        }
    }

    override fun pause() {
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        } catch (_: Throwable) {
        }
    }

    override fun resume() {
        try {
            val player = mediaPlayer
            if (player != null) {
                player.play()
            } else if (currentStream != null) {
                play(currentStream!!)
            }
        } catch (_: Throwable) {
        }
    }

    override fun setVolume(volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
        try {
            mediaPlayer?.volume = (currentVolume * 100).toInt().coerceIn(0, 100)
        } catch (_: Throwable) {
        }
    }

    override fun selectQuality(qualityId: String?) {
        // LibVLC handles adaptive bitrate internally for HLS/DASH streams
    }

    override fun stop() {
        try {
            mediaPlayer?.stop()
        } catch (_: Throwable) {
        }
        currentStream = null
        _playbackError.value = null
        _availableQualities.value = emptyList()
        _playbackState.value = PlaybackState.Idle
    }

    override fun release() {
        try {
            mediaPlayer?.setEventListener(null)
            mediaPlayer?.detachViews()
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Throwable) {
        }
        mediaPlayer = null
        try {
            libVlc?.release()
        } catch (_: Throwable) {
        }
        libVlc = null
        attachedLayout = null
        currentStream = null
        _playbackState.value = PlaybackState.Idle
    }

    private fun ensureLibVlc(): LibVLC {
        libVlc?.let { return it }
        val options = arrayListOf(
            "--no-drop-late-frames",
            "--no-skip-frames",
            "--rtsp-tcp"
        )
        return LibVLC(context.applicationContext, options).also { libVlc = it }
    }

    private fun ensureMediaPlayer(vlc: LibVLC): MediaPlayer {
        mediaPlayer?.let { return it }
        return MediaPlayer(vlc).also { player ->
            player.setEventListener(eventListener)
            mediaPlayer = player
        }
    }

    private companion object {
        const val TAG = "LibVlcPlayer"
    }
}
