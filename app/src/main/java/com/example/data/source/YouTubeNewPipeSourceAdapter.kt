package com.example.data.source

import com.example.core.logging.AppLogger
import com.example.core.network.UrlValidator
import com.example.domain.model.EngineType
import com.example.domain.model.ResolvedStream
import com.example.domain.model.StreamAvailability
import com.example.domain.model.StreamQualityOption
import com.example.domain.model.StreamSource
import com.example.domain.model.StreamSourceType
import com.example.domain.repository.StreamResolutionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamType
import java.io.IOException

class YouTubeNewPipeSourceAdapter(
    private val okHttpClient: OkHttpClient,
    private val logger: AppLogger
) : StreamSourceAdapter {

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class ResolveUrlResponse(
        val endpoint: ResolveEndpoint? = null
    )

    @Serializable
    private data class ResolveEndpoint(
        val watchEndpoint: WatchEndpoint? = null
    )

    @Serializable
    private data class WatchEndpoint(
        val videoId: String? = null
    )

    @Volatile
    private var initialized = false

    private fun ensureInitialized() {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    NewPipe.init(NewPipeOkHttpDownloader(okHttpClient))
                    initialized = true
                }
            }
        }
    }

    override fun supports(source: StreamSource): Boolean {
        return source.sourceType == StreamSourceType.YOUTUBE_LIVE
    }

    override suspend fun checkAvailability(source: StreamSource): SourceAvailabilityCheck =
        withContext(Dispatchers.IO) {
            if (!UrlValidator.isValidStreamUrl(source.pageUrl)) {
                return@withContext SourceAvailabilityCheck(
                    availability = StreamAvailability.UNAVAILABLE,
                    statusNote = "Invalid source URL"
                )
            }
            try {
                ensureInitialized()
                val watchUrl = resolveCanonicalWatchUrl(source.pageUrl)
                    ?: return@withContext SourceAvailabilityCheck(
                        availability = StreamAvailability.TEMPORARILY_OFFLINE,
                        statusNote = "No active live stream on channel"
                    )

                val info = StreamInfo.getInfo(ServiceList.YouTube, watchUrl)
                val isLive = info.streamType == StreamType.LIVE_STREAM ||
                    info.streamType == StreamType.AUDIO_LIVE_STREAM
                val hasPlayableManifest = !info.hlsUrl.isNullOrBlank() ||
                    !info.dashMpdUrl.isNullOrBlank() ||
                    info.videoStreams.isNotEmpty()

                when {
                    isLive && hasPlayableManifest -> SourceAvailabilityCheck(
                        availability = StreamAvailability.AVAILABLE,
                        statusNote = "Active YouTube live broadcast"
                    )
                    hasPlayableManifest -> SourceAvailabilityCheck(
                        availability = StreamAvailability.AVAILABLE,
                        statusNote = "Public stream endpoint available"
                    )
                    else -> SourceAvailabilityCheck(
                        availability = StreamAvailability.TEMPORARILY_OFFLINE,
                        statusNote = "No active live feed at this time"
                    )
                }
            } catch (e: IOException) {
                logger.w(TAG, "Network check failed for ${source.id}: ${e.message}")
                SourceAvailabilityCheck(
                    availability = StreamAvailability.UNKNOWN,
                    statusNote = "Unable to reach provider"
                )
            } catch (e: Exception) {
                logger.w(TAG, "Availability check failed for ${source.id}: ${e.message}")
                val isBotGate = isBotVerificationError(e)
                SourceAvailabilityCheck(
                    availability = StreamAvailability.TEMPORARILY_OFFLINE,
                    statusNote = if (isBotGate) {
                        "YouTube requires sign-in verification on this network"
                    } else {
                        "Broadcast offline or temporarily unavailable"
                    }
                )
            }
        }

    override suspend fun resolve(source: StreamSource): StreamResolutionResult =
        withContext(Dispatchers.IO) {
            if (!UrlValidator.isValidStreamUrl(source.pageUrl)) {
                return@withContext StreamResolutionResult.Unavailable(
                    reason = "Source URL is invalid.",
                    isTemporary = false
                )
            }
            try {
                ensureInitialized()
                val watchUrl = resolveCanonicalWatchUrl(source.pageUrl)
                    ?: return@withContext StreamResolutionResult.Unavailable(
                        reason = "This channel does not have an active live broadcast right now.",
                        isTemporary = true
                    )

                val info = StreamInfo.getInfo(ServiceList.YouTube, watchUrl)
                val isLive = info.streamType == StreamType.LIVE_STREAM ||
                    info.streamType == StreamType.AUDIO_LIVE_STREAM

                val hlsUrl = info.hlsUrl?.takeIf { UrlValidator.isValidStreamUrl(it) }
                val dashUrl = info.dashMpdUrl?.takeIf { UrlValidator.isValidStreamUrl(it) }
                val directMuxedUrl = info.videoStreams
                    .firstOrNull { it.isUrl && UrlValidator.isValidStreamUrl(it.content) }
                    ?.content

                val playbackUrl = hlsUrl ?: dashUrl ?: directMuxedUrl
                if (playbackUrl == null) {
                    return@withContext StreamResolutionResult.Unavailable(
                        reason = "This source is not currently broadcasting a playable stream.",
                        isTemporary = true
                    )
                }

                val mimeType = when {
                    hlsUrl != null -> "application/x-mpegURL"
                    dashUrl != null -> "application/dash+xml"
                    else -> "video/mp4"
                }

                val qualities = info.videoStreams
                    .mapNotNull { stream ->
                        val res = stream.getResolution()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val numericHeight = res.filter { it.isDigit() }.toIntOrNull()
                        StreamQualityOption(
                            id = res,
                            label = res,
                            height = numericHeight,
                            bitrate = stream.bitrate.takeIf { it > 0 }
                        )
                    }
                    .distinctBy { it.id }
                    .sortedByDescending { it.height ?: 0 }

                StreamResolutionResult.Success(
                    ResolvedStream(
                        sourceId = source.id,
                        playbackUrl = playbackUrl,
                        mimeType = mimeType,
                        preferredBackend = EngineType.MEDIA3,
                        qualities = qualities,
                        isLive = isLive
                    )
                )
            } catch (e: IOException) {
                logger.w(TAG, "Network failure resolving ${source.id}", e)
                StreamResolutionResult.NetworkError("Network connection failed while resolving stream.")
            } catch (e: Exception) {
                logger.w(TAG, "Extraction failed for ${source.id}", e)
                val reason = if (isBotVerificationError(e)) {
                    "YouTube blocked automated access on this network. Select NASA+ Official Live instead."
                } else {
                    "This source is temporarily unavailable."
                }
                StreamResolutionResult.Unavailable(
                    reason = reason,
                    isTemporary = true
                )
            }
        }

    /**
     * Resolves YouTube vanity channel live URLs (e.g. `https://www.youtube.com/@NASA/live`)
     * to a canonical `https://www.youtube.com/watch?v=<videoId>` URL supported by NewPipeExtractor.
     */
    private fun resolveCanonicalWatchUrl(pageUrl: String): String? {
        if (pageUrl.contains("/watch?v=") || pageUrl.contains("youtu.be/")) {
            return pageUrl
        }
        val payload = buildJsonObject {
            put("url", pageUrl)
            put("context", buildJsonObject {
                put("client", buildJsonObject {
                    put("clientName", "WEB")
                    put("clientVersion", "2.20241201.00.00")
                })
            })
        }.toString()
        val request = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/navigation/resolve_url")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .build()

        return okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string().orEmpty()
            val parsed = json.decodeFromString<ResolveUrlResponse>(body)
            val videoId = parsed.endpoint?.watchEndpoint?.videoId?.takeIf { it.isNotBlank() }
                ?: return null
            "https://www.youtube.com/watch?v=$videoId"
        }
    }

    private fun isBotVerificationError(throwable: Throwable): Boolean {
        val msg = generateSequence(throwable) { it.cause }
            .mapNotNull { it.message }
            .joinToString(" ")
        return msg.contains("Sign in to confirm", ignoreCase = true) ||
            msg.contains("bot", ignoreCase = true) ||
            msg.contains("LOGIN_REQUIRED", ignoreCase = true)
    }

    private companion object {
        const val TAG = "YouTubeAdapter"
    }
}
