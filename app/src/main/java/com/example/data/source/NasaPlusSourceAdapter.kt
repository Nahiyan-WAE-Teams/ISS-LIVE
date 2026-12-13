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
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URI

/**
 * Official NASA+ adapter powered by the public NASA+ WordPress REST API
 * (`https://plus.nasa.gov/wp-json/nasaplus/v1/live-streams`).
 * Dynamically extracts active HLS (.m3u8) live streams, verifies both the master
 * and variant playlists, and parses quality renditions without hardcoding URLs.
 */
class NasaPlusSourceAdapter(
    private val okHttpClient: OkHttpClient,
    private val logger: AppLogger
) : StreamSourceAdapter {

    private val json = Json { ignoreUnknownKeys = true }
    private val resolutionRegex = Regex("""RESOLUTION=\d+x(\d+)""")
    private val bandwidthRegex = Regex("""BANDWIDTH=(\d+)""")

    @Serializable
    private data class NasaPlusLiveEntry(
        val title: String? = null,
        @SerialName("live-stream-link")
        val liveStreamLink: String? = null
    )

    override fun supports(source: StreamSource): Boolean {
        return source.sourceType == StreamSourceType.OFFICIAL_WEB_FEED
    }

    override suspend fun checkAvailability(source: StreamSource): SourceAvailabilityCheck =
        withContext(Dispatchers.IO) {
            try {
                val entry = findMatchingEntry(source)
                val manifestUrl = entry?.liveStreamLink?.takeIf { UrlValidator.isValidStreamUrl(it) }
                if (manifestUrl == null) {
                    return@withContext SourceAvailabilityCheck(
                        availability = StreamAvailability.TEMPORARILY_OFFLINE,
                        statusNote = "No active public NASA+ feed at this time"
                    )
                }
                val verification = verifyHlsPlayable(manifestUrl)
                if (verification != null) {
                    SourceAvailabilityCheck(
                        availability = StreamAvailability.AVAILABLE,
                        statusNote = entry.title ?: "NASA+ live broadcast verified"
                    )
                } else {
                    SourceAvailabilityCheck(
                        availability = StreamAvailability.TEMPORARILY_OFFLINE,
                        statusNote = "NASA+ manifest reachable but stream segments unavailable"
                    )
                }
            } catch (e: IOException) {
                logger.w(TAG, "NASA+ check network error: ${e.message}")
                SourceAvailabilityCheck(
                    availability = StreamAvailability.UNKNOWN,
                    statusNote = "Unable to reach NASA+"
                )
            } catch (e: Exception) {
                logger.w(TAG, "NASA+ check error: ${e.message}")
                SourceAvailabilityCheck(
                    availability = StreamAvailability.TEMPORARILY_OFFLINE,
                    statusNote = "NASA+ feed unavailable"
                )
            }
        }

    override suspend fun resolve(source: StreamSource): StreamResolutionResult =
        withContext(Dispatchers.IO) {
            try {
                val entry = findMatchingEntry(source)
                val manifestUrl = entry?.liveStreamLink?.takeIf { UrlValidator.isValidStreamUrl(it) }
                    ?: return@withContext StreamResolutionResult.Unavailable(
                        reason = "No active public NASA+ live stream is currently scheduled.",
                        isTemporary = true
                    )

                val verified = verifyHlsPlayable(manifestUrl)
                    ?: return@withContext StreamResolutionResult.Unavailable(
                        reason = "NASA+ stream is currently offline or preparing.",
                        isTemporary = true
                    )

                StreamResolutionResult.Success(
                    ResolvedStream(
                        sourceId = source.id,
                        playbackUrl = verified.resolvedMasterUrl,
                        mimeType = "application/x-mpegURL",
                        preferredBackend = EngineType.MEDIA3,
                        qualities = verified.qualities,
                        isLive = verified.isLive
                    )
                )
            } catch (e: IOException) {
                StreamResolutionResult.NetworkError("Could not reach NASA+ over the network.")
            } catch (e: Exception) {
                logger.w(TAG, "NASA+ resolve error", e)
                StreamResolutionResult.Unavailable(
                    reason = "NASA+ stream is currently unavailable.",
                    isTemporary = true
                )
            }
        }

    private fun findMatchingEntry(source: StreamSource): NasaPlusLiveEntry? {
        if (!UrlValidator.isValidStreamUrl(source.pageUrl)) return null
        val request = Request.Builder()
            .url(source.pageUrl)
            .header("User-Agent", "ISSLiveAndroid/1.0")
            .header("Accept", "application/json")
            .get()
            .build()

        val entries = okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string().orEmpty().trim()
            if (!body.startsWith("[")) return null
            json.decodeFromString<List<NasaPlusLiveEntry>>(body)
        }

        val validEntries = entries.filter { !it.liveStreamLink.isNullOrBlank() }
        if (validEntries.isEmpty()) return null

        return when (source.id) {
            SOURCE_ID_SECONDARY -> validEntries.getOrNull(1)
            else -> validEntries.firstOrNull {
                it.title?.contains("NASA+", ignoreCase = true) == true
            } ?: validEntries.firstOrNull()
        }
    }

    private data class VerifiedHls(
        val resolvedMasterUrl: String,
        val qualities: List<StreamQualityOption>,
        val isLive: Boolean
    )

    private fun verifyHlsPlayable(masterUrl: String): VerifiedHls? {
        val masterReq = Request.Builder()
            .url(masterUrl)
            .header("User-Agent", "ISSLiveAndroid/1.0")
            .get()
            .build()

        val (finalMasterUrl, masterBody) = okHttpClient.newCall(masterReq).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val text = resp.body?.string().orEmpty()
            if (!text.contains("#EXTM3U")) return null
            resp.request.url.toString() to text
        }

        val firstVariantRel = masterBody.lines()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && !it.startsWith("#") }

        val isLive = if (firstVariantRel != null) {
            val variantUrl = URI(finalMasterUrl).resolve(firstVariantRel).toString()
            if (!UrlValidator.isValidStreamUrl(variantUrl)) return null
            val variantReq = Request.Builder()
                .url(variantUrl)
                .header("User-Agent", "ISSLiveAndroid/1.0")
                .get()
                .build()
            okHttpClient.newCall(variantReq).execute().use { vResp ->
                if (!vResp.isSuccessful) return null
                val vBody = vResp.body?.string().orEmpty()
                if (!vBody.contains("#EXTM3U")) return null
                !vBody.contains("#EXT-X-PLAYLIST-TYPE:VOD")
            }
        } else {
            !masterBody.contains("#EXT-X-PLAYLIST-TYPE:VOD")
        }

        val qualities = parseHlsQualities(masterBody)
        return VerifiedHls(
            resolvedMasterUrl = finalMasterUrl,
            qualities = qualities,
            isLive = isLive
        )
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

    companion object {
        const val SOURCE_ID_PRIMARY = "nasa_plus_live"
        const val SOURCE_ID_SECONDARY = "nasa_plus_secondary"
        private const val TAG = "NasaPlusAdapter"
    }
}
