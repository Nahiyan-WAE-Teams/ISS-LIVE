package com.example.domain.model

enum class PlaybackBackend {
    AUTO,
    MEDIA3,
    LIBVLC
}

enum class EngineType {
    MEDIA3,
    LIBVLC
}

enum class ThemePreference {
    SYSTEM,
    DARK,
    LIGHT
}

enum class PlaybackErrorType {
    NETWORK_OFFLINE,
    SOURCE_UNAVAILABLE,
    DECODER_OR_FORMAT,
    STREAM_INTERRUPTED,
    UNKNOWN
}

data class PlaybackError(
    val type: PlaybackErrorType,
    val message: String,
    val isRetryable: Boolean,
    val technicalSummary: String? = null
)

sealed interface PlaybackState {
    data object Idle : PlaybackState
    data class Resolving(val sourceTitle: String) : PlaybackState
    data class Connecting(val engine: EngineType) : PlaybackState
    data class Buffering(val engine: EngineType, val isLive: Boolean = true) : PlaybackState
    data class Playing(val engine: EngineType, val isLive: Boolean = true) : PlaybackState
    data class Paused(val engine: EngineType) : PlaybackState
    data class Reconnecting(
        val engine: EngineType,
        val attempt: Int,
        val maxAttempts: Int
    ) : PlaybackState
    data class Unavailable(val message: String) : PlaybackState
    data class Failed(val error: PlaybackError) : PlaybackState
}
