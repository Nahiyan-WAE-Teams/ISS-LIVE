package com.example.data.source

import com.example.core.logging.AppLogger
import com.example.domain.model.EngineType
import com.example.domain.model.StreamAvailability
import com.example.domain.model.StreamSource
import com.example.domain.model.StreamSourceType
import com.example.domain.repository.StreamResolutionResult
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NasaPlusSourceAdapterTest {

    private val noOpLogger = object : AppLogger {
        override fun d(tag: String, message: String) = Unit
        override fun w(tag: String, message: String, throwable: Throwable?) = Unit
        override fun e(tag: String, message: String, throwable: Throwable?) = Unit
    }

    private fun clientWithHandler(handler: (String) -> Pair<Int, String>): OkHttpClient {
        val interceptor = Interceptor { chain ->
            val request = chain.request()
            val (code, body) = handler(request.url.toString())
            val contentType = if (body.trimStart().startsWith("[")) {
                "application/json".toMediaType()
            } else {
                "application/vnd.apple.mpegurl".toMediaType()
            }
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code == 200) "OK" else "Error")
                .body(body.toResponseBody(contentType))
                .build()
        }
        return OkHttpClient.Builder().addInterceptor(interceptor).build()
    }

    private val primarySource = StreamSource(
        id = NasaPlusSourceAdapter.SOURCE_ID_PRIMARY,
        title = "NASA+ Official Live",
        description = "Official NASA+ linear stream",
        provider = "NASA+",
        sourceType = StreamSourceType.OFFICIAL_WEB_FEED,
        availability = StreamAvailability.UNKNOWN,
        pageUrl = "https://plus.nasa.gov/wp-json/nasaplus/v1/live-streams"
    )

    private val secondarySource = primarySource.copy(
        id = NasaPlusSourceAdapter.SOURCE_ID_SECONDARY,
        title = "NASA+ Special Event Feed"
    )

    @Test
    fun `resolve parses primary NASA+ live feed, qualities, and live playlist flag`() = runTest {
        val client = clientWithHandler { url ->
            when (url) {
                "https://plus.nasa.gov/wp-json/nasaplus/v1/live-streams" -> 200 to """
                    [
                      {"title": "MediaTailor | NASA+", "live-stream-link": "https://cdn.example.com/live/master.m3u8"},
                      {"title": "Mission Special", "live-stream-link": "https://cdn.example.com/special/master.m3u8"}
                    ]
                """.trimIndent()
                "https://cdn.example.com/live/master.m3u8" -> 200 to """
                    #EXTM3U
                    #EXT-X-STREAM-INF:BANDWIDTH=3500000,RESOLUTION=1920x1080
                    variant_1080.m3u8
                    #EXT-X-STREAM-INF:BANDWIDTH=1200000,RESOLUTION=1280x720
                    variant_720.m3u8
                """.trimIndent()
                "https://cdn.example.com/live/variant_1080.m3u8" -> 200 to """
                    #EXTM3U
                    #EXT-X-TARGETDURATION:6
                    #EXTINF:6.0,
                    seg1.ts
                """.trimIndent()
                else -> 404 to "Not found"
            }
        }

        val adapter = NasaPlusSourceAdapter(client, noOpLogger)
        val availability = adapter.checkAvailability(primarySource)
        assertEquals(StreamAvailability.AVAILABLE, availability.availability)

        val result = adapter.resolve(primarySource)
        assertTrue(result is StreamResolutionResult.Success)
        val stream = (result as StreamResolutionResult.Success).stream
        assertEquals("https://cdn.example.com/live/master.m3u8", stream.playbackUrl)
        assertEquals(EngineType.MEDIA3, stream.preferredBackend)
        assertTrue(stream.isLive)
        assertEquals(listOf("1080p", "720p"), stream.qualities.map { it.label })
    }

    @Test
    fun `resolve returns Unavailable when master is 200 but variant playlist is 404`() = runTest {
        val client = clientWithHandler { url ->
            when (url) {
                "https://plus.nasa.gov/wp-json/nasaplus/v1/live-streams" -> 200 to """
                    [{"title": "NASA+", "live-stream-link": "https://cdn.example.com/stale/master.m3u8"}]
                """.trimIndent()
                "https://cdn.example.com/stale/master.m3u8" -> 200 to """
                    #EXTM3U
                    #EXT-X-STREAM-INF:BANDWIDTH=2000000,RESOLUTION=1280x720
                    master_2000.m3u8
                """.trimIndent()
                else -> 404 to "Not found"
            }
        }

        val adapter = NasaPlusSourceAdapter(client, noOpLogger)
        val availability = adapter.checkAvailability(primarySource)
        assertEquals(StreamAvailability.TEMPORARILY_OFFLINE, availability.availability)

        val result = adapter.resolve(primarySource)
        assertTrue(result is StreamResolutionResult.Unavailable)
    }

    @Test
    fun `secondary source selects second live feed and detects VOD flag`() = runTest {
        val client = clientWithHandler { url ->
            when (url) {
                "https://plus.nasa.gov/wp-json/nasaplus/v1/live-streams" -> 200 to """
                    [
                      {"title": "MediaTailor | NASA+", "live-stream-link": "https://cdn.example.com/live/master.m3u8"},
                      {"title": "Roman Telescope Reveal", "live-stream-link": "https://cdn.example.com/roman/master.m3u8"}
                    ]
                """.trimIndent()
                "https://cdn.example.com/roman/master.m3u8" -> 200 to """
                    #EXTM3U
                    #EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1280x720
                    index.m3u8
                """.trimIndent()
                "https://cdn.example.com/roman/index.m3u8" -> 200 to """
                    #EXTM3U
                    #EXT-X-PLAYLIST-TYPE:VOD
                    #EXTINF:6.0,
                    seg1.ts
                """.trimIndent()
                else -> 404 to "Not found"
            }
        }

        val adapter = NasaPlusSourceAdapter(client, noOpLogger)
        val result = adapter.resolve(secondarySource)
        assertTrue(result is StreamResolutionResult.Success)
        val stream = (result as StreamResolutionResult.Success).stream
        assertEquals("https://cdn.example.com/roman/master.m3u8", stream.playbackUrl)
        assertFalse(stream.isLive)
    }
}
