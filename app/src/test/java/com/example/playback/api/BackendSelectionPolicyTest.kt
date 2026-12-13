package com.example.playback.api

import com.example.domain.model.EngineType
import com.example.domain.model.PlaybackBackend
import com.example.domain.model.PlaybackError
import com.example.domain.model.PlaybackErrorType
import com.example.domain.model.ResolvedStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackendSelectionPolicyTest {

    private val policy = BackendSelectionPolicy()

    private val hlsStream = ResolvedStream(
        sourceId = "nasa_iss_youtube_official",
        playbackUrl = "https://example.com/live/manifest.m3u8",
        mimeType = "application/x-mpegURL",
        preferredBackend = EngineType.MEDIA3
    )

    @Test
    fun `auto selects Media3 for HLS stream`() {
        val engine = policy.selectInitialEngine(hlsStream, PlaybackBackend.AUTO)
        assertEquals(EngineType.MEDIA3, engine)
    }

    @Test
    fun `manual override selects requested backend`() {
        assertEquals(EngineType.LIBVLC, policy.selectInitialEngine(hlsStream, PlaybackBackend.LIBVLC))
        assertEquals(EngineType.MEDIA3, policy.selectInitialEngine(hlsStream, PlaybackBackend.MEDIA3))
    }

    @Test
    fun `auto falls back from Media3 to LibVLC once on playback failure`() {
        val error = PlaybackError(
            type = PlaybackErrorType.DECODER_OR_FORMAT,
            message = "Decoder error",
            isRetryable = false
        )
        val fallback = policy.selectFallbackEngine(
            currentEngine = EngineType.MEDIA3,
            preference = PlaybackBackend.AUTO,
            error = error,
            fallbackAlreadyAttempted = false
        )
        assertEquals(EngineType.LIBVLC, fallback)
    }

    @Test
    fun `fallback never loops back to Media3 or repeats`() {
        val error = PlaybackError(
            type = PlaybackErrorType.STREAM_INTERRUPTED,
            message = "Interrupted",
            isRetryable = true
        )
        assertNull(
            policy.selectFallbackEngine(
                currentEngine = EngineType.MEDIA3,
                preference = PlaybackBackend.AUTO,
                error = error,
                fallbackAlreadyAttempted = true
            )
        )
        assertNull(
            policy.selectFallbackEngine(
                currentEngine = EngineType.LIBVLC,
                preference = PlaybackBackend.AUTO,
                error = error,
                fallbackAlreadyAttempted = false
            )
        )
    }

    @Test
    fun `network offline error does not trigger engine fallback`() {
        val offlineError = PlaybackError(
            type = PlaybackErrorType.NETWORK_OFFLINE,
            message = "Offline",
            isRetryable = true
        )
        assertNull(
            policy.selectFallbackEngine(
                currentEngine = EngineType.MEDIA3,
                preference = PlaybackBackend.AUTO,
                error = offlineError,
                fallbackAlreadyAttempted = false
            )
        )
    }
}
