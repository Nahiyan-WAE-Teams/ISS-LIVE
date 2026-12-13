package com.example.data.repository

import com.example.core.network.NetworkMonitor
import com.example.data.source.SourceAvailabilityCheck
import com.example.data.source.StreamSourceAdapter
import com.example.domain.model.EngineType
import com.example.domain.model.ResolvedStream
import com.example.domain.model.StreamAvailability
import com.example.domain.model.StreamSource
import com.example.domain.model.StreamSourceType
import com.example.domain.repository.StreamResolutionResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultStreamRepositoryTest {

    private class FakeNetworkMonitor(initialOnline: Boolean = true) : NetworkMonitor {
        private val state = MutableStateFlow(initialOnline)
        override val isOnline: StateFlow<Boolean> = state
        override fun currentOnlineStatus(): Boolean = state.value
        fun setOnline(online: Boolean) {
            state.value = online
        }
    }

    private val testSource = StreamSource(
        id = "test_iss",
        title = "ISS Test Stream",
        description = "Test feed",
        provider = "NASA",
        sourceType = StreamSourceType.YOUTUBE_LIVE,
        availability = StreamAvailability.UNKNOWN,
        pageUrl = "https://www.youtube.com/watch?v=sdqmf-ZuWJ4"
    )

    @Test
    fun `resolveStream returns NetworkError immediately when offline`() = runTest {
        val networkMonitor = FakeNetworkMonitor(initialOnline = false)
        val adapter = object : StreamSourceAdapter {
            override fun supports(source: StreamSource) = true
            override suspend fun checkAvailability(source: StreamSource) =
                SourceAvailabilityCheck(StreamAvailability.AVAILABLE)
            override suspend fun resolve(source: StreamSource): StreamResolutionResult {
                error("Should not call adapter when offline")
            }
        }
        val repo = DefaultStreamRepository(
            adapters = listOf(adapter),
            networkMonitor = networkMonitor,
            initialCatalog = listOf(testSource)
        )

        val result = repo.resolveStream(testSource.id)
        assertTrue(result is StreamResolutionResult.NetworkError)
    }

    @Test
    fun `resolveStream updates source availability on success and unavailability`() = runTest {
        val networkMonitor = FakeNetworkMonitor(initialOnline = true)
        var shouldSucceed = true
        val adapter = object : StreamSourceAdapter {
            override fun supports(source: StreamSource) = true
            override suspend fun checkAvailability(source: StreamSource) =
                SourceAvailabilityCheck(StreamAvailability.AVAILABLE)
            override suspend fun resolve(source: StreamSource): StreamResolutionResult {
                return if (shouldSucceed) {
                    StreamResolutionResult.Success(
                        ResolvedStream(
                            sourceId = source.id,
                            playbackUrl = "https://example.com/live.m3u8",
                            mimeType = "application/x-mpegURL",
                            preferredBackend = EngineType.MEDIA3
                        )
                    )
                } else {
                    StreamResolutionResult.Unavailable("Feed offline", isTemporary = true)
                }
            }
        }
        val repo = DefaultStreamRepository(
            adapters = listOf(adapter),
            networkMonitor = networkMonitor,
            clockMs = { 1234L },
            initialCatalog = listOf(testSource)
        )

        val success = repo.resolveStream(testSource.id)
        assertTrue(success is StreamResolutionResult.Success)
        assertEquals(StreamAvailability.AVAILABLE, repo.getSourceById(testSource.id)?.availability)

        shouldSucceed = false
        val unavailable = repo.resolveStream(testSource.id)
        assertTrue(unavailable is StreamResolutionResult.Unavailable)
        assertEquals(
            StreamAvailability.TEMPORARILY_OFFLINE,
            repo.getSourceById(testSource.id)?.availability
        )
    }
}
