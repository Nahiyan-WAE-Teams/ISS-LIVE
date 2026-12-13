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
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

class DirectHlsSourceAdapter(
    private val okHttpClient: OkHttpClient,
    private val logger: AppLogger
) : StreamSourceAdapter {

    private val resolutionRegex = Regex("""RESOLUTION=\d+x(\d+)""")
    private val bandwidthRegex = Regex("""BANDWIDTH=(\d+)""")

    override fun supports(source: StreamSource): Boolean {
        return source.sourceType == StreamSourceType.OFFICIAL_DIRECT_HLS
    }

    override suspend fun checkAvailability(source: StreamSource): SourceAvailabilityCheck =
        withContext(Dispatchers.IO) {
            if (!UrlValidator.isValidStreamUrl(source.pageUrl)) {
                return@withContext SourceAvailabilityCheck(
                    availability = StreamAvailability.UNAVAILABLE,
                    statusNote = "Invalid stream URL"
                )
            }
            try {
                val request = Request.Builder().url(source.pageUrl).get().build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext SourceAvailabilityCheck(
                            availability = StreamAvailability.TEMPORARILY_OFFLINE,
                            statusNote = "HTTP ${response.code}"
                        )
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.contains("#EXTM3U") || body.contains("<MPD")) {
                        SourceAvailabilityCheck(
                            availability = StreamAvailability.AVAILABLE,
                            statusNote = "Direct manifest verified"
                        )
                    } else {
                        SourceAvailabilityCheck(
                            availability = StreamAvailability.UNAVAILABLE,
                            statusNote = "Unsupported manifest response"
                        )
                    }
                }
            } catch (e: IOException) {
                logger.w(TAG, "Direct HLS check failed: ${e.message}")
                SourceAvailabilityCheck(
                    availability = StreamAvailability.UNKNOWN,
                    statusNote = "Network unreachable"
                )
            }
        }

    override suspend fun resolve(source: StreamSource): StreamResolutionResult =
        withContext(Dispatchers.IO) {
            if (!UrlValidator.isValidStreamUrl(source.pageUrl)) {
                return@withContext StreamResolutionResult.Unavailable(
                    reason = "Invalid stream URL.",
                    isTemporary = false
                )
            }
            try {
                val request = Request.Builder().url(source.pageUrl).get().build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext StreamResolutionResult.Unavailable(
                            reason = "Direct stream returned HTTP ${response.code}.",
                            isTemporary = true
                        )
                    }
                    val body = response.body?.string().orEmpty()
                    val isHls = body.contains("#EXTM3U")
                    val isDash = body.contains("<MPD")
                    if (!isHls && !isDash) {
                        return@withContext StreamResolutionResult.Unavailable(
                            reason = "Source did not return a valid HLS or DASH playlist.",
                            isTemporary = true
                        )
                    }
                    val qualities = if (isHls) parseHlsQualities(body) else emptyList()
                    StreamResolutionResult.Success(
                        ResolvedStream(
                            sourceId = source.id,
                            playbackUrl = response.request.url.toString(),
                            mimeType = if (isHls) "application/x-mpegURL" else "application/dash+xml",
                            preferredBackend = EngineType.MEDIA3,
                            qualities = qualities,
                            isLive = true
                        )
                    )
                }
            } catch (e: IOException) {
                StreamResolutionResult.NetworkError("Network error while verifying stream.")
            } catch (e: Exception) {
                logger.w(TAG, "Direct HLS resolve failed", e)
                StreamResolutionResult.Unavailable(
                    reason = "Unable to open direct stream.",
                    isTemporary = true
                )
            }
        }

    private fun parseHlsQualities(manifest: String): List<StreamQualityOption> {
        return manifest.lines()
            .filter { it.startsWith("#EXT-X-STREAM-INF") }
            .mapNotNull { line ->
                val height = resolutionRegex.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    ?: return@mapNotNull null
                val bitrate = bandwidthRegex.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()
                StreamQualityOption(
                    id = "${height}p",
                    label = "${height}p",
                    height = height,
                    bitrate = bitrate
                )
            }
            .distinctBy { it.id }
            .sortedByDescending { it.height ?: 0 }
    }

    private companion object {
        const val TAG = "DirectHlsAdapter"
    }
}
