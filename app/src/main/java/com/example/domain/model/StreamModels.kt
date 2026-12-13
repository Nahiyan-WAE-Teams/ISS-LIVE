package com.example.domain.model

enum class StreamSourceType {
    OFFICIAL_DIRECT_HLS,
    OFFICIAL_WEB_FEED,
    YOUTUBE_LIVE
}

enum class StreamAvailability {
    AVAILABLE,
    RESOLVING,
    UNAVAILABLE,
    TEMPORARILY_OFFLINE,
    UNKNOWN
}

data class StreamQualityOption(
    val id: String,
    val label: String,
    val height: Int? = null,
    val bitrate: Int? = null
)

data class StreamSource(
    val id: String,
    val title: String,
    val description: String?,
    val provider: String,
    val sourceType: StreamSourceType,
    val availability: StreamAvailability,
    val pageUrl: String,
    val lastCheckedEpochMs: Long? = null,
    val statusNote: String? = null
)

data class ResolvedStream(
    val sourceId: String,
    val playbackUrl: String,
    val mimeType: String?,
    val headers: Map<String, String> = emptyMap(),
    val preferredBackend: EngineType? = null,
    val qualities: List<StreamQualityOption> = emptyList(),
    val isLive: Boolean = true
)
