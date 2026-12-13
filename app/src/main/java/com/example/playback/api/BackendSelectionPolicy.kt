package com.example.playback.api

import com.example.domain.model.EngineType
import com.example.domain.model.PlaybackBackend
import com.example.domain.model.PlaybackError
import com.example.domain.model.PlaybackErrorType
import com.example.domain.model.ResolvedStream

class BackendSelectionPolicy {

    fun selectInitialEngine(
        stream: ResolvedStream,
        preference: PlaybackBackend
    ): EngineType {
        return when (preference) {
            PlaybackBackend.MEDIA3 -> EngineType.MEDIA3
            PlaybackBackend.LIBVLC -> EngineType.LIBVLC
            PlaybackBackend.AUTO -> {
                val mime = stream.mimeType?.lowercase().orEmpty()
                val isAdaptiveOrStandard = mime.contains("mpegurl") ||
                    mime.contains("dash") ||
                    mime.contains("mp4") ||
                    stream.playbackUrl.contains(".m3u8", ignoreCase = true) ||
                    stream.playbackUrl.contains(".mpd", ignoreCase = true)
                if (isAdaptiveOrStandard) {
                    stream.preferredBackend ?: EngineType.MEDIA3
                } else {
                    stream.preferredBackend ?: EngineType.LIBVLC
                }
            }
        }
    }

    fun selectFallbackEngine(
        currentEngine: EngineType,
        preference: PlaybackBackend,
        error: PlaybackError,
        fallbackAlreadyAttempted: Boolean
    ): EngineType? {
        if (preference != PlaybackBackend.AUTO) return null
        if (fallbackAlreadyAttempted) return null
        if (error.type == PlaybackErrorType.NETWORK_OFFLINE) return null
        return when (currentEngine) {
            EngineType.MEDIA3 -> EngineType.LIBVLC
            EngineType.LIBVLC -> null
        }
    }
}
