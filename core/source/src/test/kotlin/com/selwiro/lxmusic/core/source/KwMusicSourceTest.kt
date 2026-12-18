package com.selwiro.lxmusic.core.source

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class KwMusicSourceTest {
    private lateinit var server: MockWebServer
    private lateinit var source: KwMusicSource

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        source = KwMusicSource(
            httpClient = OkHttpClient.Builder().build(),
            baseUrl = server.url("/r.s"),
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun buildsRequestAndParsesSearchPage() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(FIXTURE),
        )

        val page = source.searchMusic(query = "周杰伦", page = 2, limit = 2)

        assertEquals(SourceId("kw"), page.source)
        assertEquals(2, page.page)
        assertEquals(2, page.limit)
        assertEquals(5, page.total)
        assertTrue(page.hasMore)
        assertEquals(2, page.items.size)

        val first = page.items[0]
        assertEquals(TrackId(SourceId("kw"), "118990"), first.id)
        assertEquals("发如雪", first.name)
        assertEquals("周杰伦", first.artist)
        assertEquals("十一月的萧邦", first.albumName)
        assertEquals("14466", first.albumId)
        assertEquals(299_000L, first.durationMs)
        assertEquals(listOf(AudioQuality.FLAC, AudioQuality.HIGH_320, AudioQuality.STANDARD_128), first.qualities)

        val second = page.items[1]
        assertEquals("晴天 & 雨天", second.name)
        assertEquals("周杰伦、方文山", second.artist)
        assertEquals(listOf(AudioQuality.HIGH_320, AudioQuality.STANDARD_128), second.qualities)

        val request = server.takeRequest(2, TimeUnit.SECONDS)
        assertNotNull(request)
        assertEquals("GET", request!!.method)
        assertEquals("/r.s", request.requestUrl?.encodedPath)
        assertEquals("周杰伦", request.requestUrl?.queryParameter("all"))
        assertEquals("1", request.requestUrl?.queryParameter("pn"))
        assertEquals("2", request.requestUrl?.queryParameter("rn"))
        assertEquals("kt", request.requestUrl?.queryParameter("client"))
        assertEquals("json", request.requestUrl?.queryParameter("rformat"))
        assertEquals("music", request.requestUrl?.queryParameter("ft"))
        assertTrue(request.getHeader("User-Agent").orEmpty().contains("Chrome"))
    }

    @Test
    fun mapsHttpErrorsToSourceException() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503))

        val error = runCatching { source.searchMusic(query = "周杰伦") }.exceptionOrNull()

        assertTrue(error is MusicSourceException)
        assertTrue(error!!.message.orEmpty().contains("HTTP 503"))
    }

    @Test
    fun rejectsResponseWithoutSongList() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"TOTAL":"0"}"""),
        )

        val error = runCatching { source.searchMusic(query = "周杰伦") }.exceptionOrNull()

        assertTrue(error is MusicSourceException)
        assertTrue(error!!.message.orEmpty().contains("no song list"))
    }

    @Test
    fun emptyResultPageIsValidAndHasNoMore() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"TOTAL":"0","abslist":[]}"""),
        )

        val page = source.searchMusic(query = "没有这首歌")

        assertTrue(page.items.isEmpty())
        assertFalse(page.hasMore)
        assertEquals(0, page.total)
    }

    companion object {
        private val FIXTURE = """
            {
              "TOTAL": "5",
              "abslist": [
                {
                  "MUSICRID": "MUSIC_118990",
                  "SONGNAME": "发如雪",
                  "ARTIST": "周杰伦",
                  "ALBUM": "十一月的萧邦",
                  "ALBUMID": "14466",
                  "DURATION": "299",
                  "N_MINFO": "level:ff,bitrate:2000,format:flac,size:34.55Mb;level:h,bitrate:100,format:ogg,size:3.39Mb;level:p,bitrate:320,format:mp3,size:11.42Mb;level:h,bitrate:128,format:mp3,size:4.57Mb;"
                },
                {
                  "MUSICRID": "MUSIC_228908",
                  "SONGNAME": "晴天 &amp; 雨天",
                  "ARTIST": "周杰伦 &amp; 方文山",
                  "ALBUM": "叶惠美",
                  "ALBUMID": "1293",
                  "DURATION": "269",
                  "N_MINFO": "level:p,bitrate:320,format:mp3,size:10.29Mb;level:h,bitrate:128,format:mp3,size:4.12Mb"
                }
              ]
            }
        """.trimIndent()
    }
}
