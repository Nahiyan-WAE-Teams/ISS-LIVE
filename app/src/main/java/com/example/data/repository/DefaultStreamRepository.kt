package com.example.data.repository

import com.example.core.network.NetworkMonitor
import com.example.data.source.NasaPlusSourceAdapter
import com.example.data.source.StreamSourceAdapter
import com.example.domain.model.StreamAvailability
import com.example.domain.model.StreamSource
import com.example.domain.model.StreamSourceType
import com.example.domain.repository.StreamRepository
import com.example.domain.repository.StreamResolutionResult
import com.example.domain.repository.UserPreferences
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

class DefaultStreamRepository(
    private val adapters: List<StreamSourceAdapter>,
    private val networkMonitor: NetworkMonitor,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    initialCatalog: List<StreamSource> = defaultIssCatalog()
) : StreamRepository {

    private val _sources = MutableStateFlow(initialCatalog)
    override val sources: StateFlow<List<StreamSource>> = _sources.asStateFlow()

    private val lastRefreshMs = AtomicLong(0L)

    override suspend fun refreshAvailability(force: Boolean) {
        if (!networkMonitor.currentOnlineStatus()) {
            return
        }
        val now = clockMs()
        val previous = lastRefreshMs.get()
        if (!force && previous > 0L && (now - previous) < REFRESH_THROTTLE_MS) {
            return
        }
        lastRefreshMs.set(now)

        val snapshot = _sources.value
        val updated = coroutineScope {
            snapshot.map { source ->
                async {
                    val adapter = adapters.firstOrNull { it.supports(source) }
                    if (adapter == null) {
                        source.copy(
                            availability = StreamAvailability.UNAVAILABLE,
                            lastCheckedEpochMs = clockMs(),
                            statusNote = "No compatible source adapter"
                        )
                    } else {
                        val check = adapter.checkAvailability(source)
                        source.copy(
                            availability = check.availability,
                            lastCheckedEpochMs = clockMs(),
                            statusNote = check.statusNote
                        )
                    }
                }
            }.awaitAll()
        }
        _sources.value = updated
    }

    override suspend fun resolveStream(sourceId: String): StreamResolutionResult {
        val source = getSourceById(sourceId)
            ?: return StreamResolutionResult.Unavailable(
                reason = "Selected stream source was not found.",
                isTemporary = false
            )

        if (!networkMonitor.currentOnlineStatus()) {
            return StreamResolutionResult.NetworkError(
                "No internet connection. Check your connection and retry."
            )
        }

        val adapter = adapters.firstOrNull { it.supports(source) }
            ?: return StreamResolutionResult.Unavailable(
                reason = "No stream resolver supports this source.",
                isTemporary = false
            )

        updateSourceState(sourceId, StreamAvailability.RESOLVING, "Resolving endpoint…")

        val result = adapter.resolve(source)
        val checkedAt = clockMs()
        when (result) {
            is StreamResolutionResult.Success -> {
                updateSourceState(
                    sourceId = sourceId,
                    availability = StreamAvailability.AVAILABLE,
                    note = if (result.stream.isLive) "Live broadcast ready" else "Stream ready",
                    checkedAt = checkedAt
                )
            }
            is StreamResolutionResult.Unavailable -> {
                updateSourceState(
                    sourceId = sourceId,
                    availability = if (result.isTemporary) {
                        StreamAvailability.TEMPORARILY_OFFLINE
                    } else {
                        StreamAvailability.UNAVAILABLE
                    },
                    note = result.reason,
                    checkedAt = checkedAt
                )
            }
            is StreamResolutionResult.NetworkError -> {
                updateSourceState(
                    sourceId = sourceId,
                    availability = StreamAvailability.UNKNOWN,
                    note = "Unable to reach provider",
                    checkedAt = checkedAt
                )
            }
        }
        return result
    }

    override fun getSourceById(sourceId: String): StreamSource? {
        return _sources.value.firstOrNull { it.id == sourceId }
    }

    private fun updateSourceState(
        sourceId: String,
        availability: StreamAvailability,
        note: String?,
        checkedAt: Long? = null
    ) {
        _sources.update { list ->
            list.map { item ->
                if (item.id == sourceId) {
                    item.copy(
                        availability = availability,
                        lastCheckedEpochMs = checkedAt ?: item.lastCheckedEpochMs,
                        statusNote = note
                    )
                } else {
                    item
                }
            }
        }
    }

    companion object {
        private const val REFRESH_THROTTLE_MS = 45_000L

        fun defaultIssCatalog(): List<StreamSource> = listOf(
            StreamSource(
                id = NasaPlusSourceAdapter.SOURCE_ID_PRIMARY,
                title = "NASA+ Official Live",
                description = "Official NASA+ live linear stream featuring orbital views, spacewalks, and mission broadcasts.",
                provider = "NASA+",
                sourceType = StreamSourceType.OFFICIAL_WEB_FEED,
                availability = StreamAvailability.UNKNOWN,
                pageUrl = "https://plus.nasa.gov/wp-json/nasaplus/v1/live-streams"
            ),
            StreamSource(
                id = NasaPlusSourceAdapter.SOURCE_ID_SECONDARY,
                title = "NASA+ Special Event Feed",
                description = "Secondary NASA+ mission and science live HLS stream when scheduled.",
                provider = "NASA+",
                sourceType = StreamSourceType.OFFICIAL_WEB_FEED,
                availability = StreamAvailability.UNKNOWN,
                pageUrl = "https://plus.nasa.gov/wp-json/nasaplus/v1/live-streams"
            ),
            StreamSource(
                id = "nasa_channel_live",
                title = "NASA Official Live Feed",
                description = "Continuous NASA YouTube live mission coverage and ISS Earth views.",
                provider = "NASA Official (YouTube)",
                sourceType = StreamSourceType.YOUTUBE_LIVE,
                availability = StreamAvailability.UNKNOWN,
                pageUrl = "https://www.youtube.com/@NASA/live"
            ),
            StreamSource(
                id = "sen_spacetv_iss",
                title = "Sen SpaceTV-1 ISS View",
                description = "4K orbital Earth view cameras mounted aboard the International Space Station.",
                provider = "Sen SpaceTV (YouTube)",
                sourceType = StreamSourceType.YOUTUBE_LIVE,
                availability = StreamAvailability.UNKNOWN,
                pageUrl = "https://www.youtube.com/@Sen/live"
            )
        )
    }
}
