package com.selwiro.lxmusic.core.source

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.concurrent.TimeUnit
import java.util.zip.Deflater

class PlatformLyricsSourceTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun kwLyricsDecompressesResponse() = runBlocking {
        val lrc = "[00:01.00]第一句\n[00:02.50]第二句"
        val prefix = "TP=content\r\nlrcx=1\r\n\r\n".toByteArray(Charsets.ISO_8859_1)
        val bytes = lrc.toByteArray(Charsets.UTF_8)
        val key = "yeelion".toByteArray(Charsets.UTF_8)
        val xored = ByteArray(bytes.size) { index ->
            (bytes[index].toInt() xor key[index % key.size].toInt()).toByte()
        }
        val encoded = Base64.getEncoder().encodeToString(xored)
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(Buffer().write(prefix + deflate(encoded.toByteArray(Charsets.UTF_8)))),
        )
        val source = KwMusicSource(
            httpClient = OkHttpClient(),
            lyricsBaseUrl = server.url("/mobi.s"),
        )

        val lyrics = source.lyrics(track(MusicSources.KW, "683465251"))

        assertEquals(listOf("第一句", "第二句"), lyrics.lines.map { it.text })
        assertEquals(listOf(1_000L, 2_500L), lyrics.lines.map { it.timeMs })
        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/mobi.s", request.requestUrl?.encodedPath)
        assertEquals("683465251", request.requestUrl?.queryParameter("rid"))
        assertEquals("0", request.requestUrl?.queryParameter("lrcx"))
    }

    @Test
    fun kgLyricsSearchesThenDownloadsBase64Lrc() = runBlocking {
        val encoded = Base64.getEncoder().encodeToString(
            "[00:01.00]小熊\n[00:02.00]依然".toByteArray(Charsets.UTF_8),
        )
        server.enqueue(jsonResponse("""{"candidates":[{"id":"880089305","accesskey":"KEY"}]}"""))
        server.enqueue(jsonResponse("""{"content":"$encoded"}"""))
        val source = KgMusicSource(
            httpClient = OkHttpClient(),
            lyricsBaseUrl = server.url("/lyrics"),
        )

        val lyrics = source.lyrics(
            track(MusicSources.KG, "684409140", extra = mapOf("hash" to "HASH_128")),
        )

        assertEquals(listOf("小熊", "依然"), lyrics.lines.map { it.text })
        val search = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/lyrics/search", search.requestUrl?.encodedPath)
        assertEquals("HASH_128", search.requestUrl?.queryParameter("hash"))
        assertEquals("小熊 (依然依然)", search.requestUrl?.queryParameter("keyword"))
        val download = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/lyrics/download", download.requestUrl?.encodedPath)
        assertEquals("880089305", download.requestUrl?.queryParameter("id"))
        assertEquals("KEY", download.requestUrl?.queryParameter("accesskey"))
        assertEquals("lrc", download.requestUrl?.queryParameter("fmt"))
    }

    @Test
    fun txLyricsParsesTranslation() = runBlocking {
        server.enqueue(
            jsonResponse(
                """
                    {
                      "code": 0,
                      "lyric": "[00:01.00]Hello\n[00:02.00]World",
                      "trans": "[00:01.00]你好\n[00:02.00]世界"
                    }
                """.trimIndent(),
            ),
        )
        val source = TxMusicSource(
            httpClient = OkHttpClient(),
            lyricsBaseUrl = server.url("/lyric"),
        )

        val lyrics = source.lyrics(track(MusicSources.TX, "000yg6pd41Ysc5"))

        assertEquals(listOf("你好", "世界"), lyrics.lines.map { it.translation })
        assertTrue(lyrics.hasTranslation)
        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/lyric", request.requestUrl?.encodedPath)
        assertEquals("000yg6pd41Ysc5", request.requestUrl?.queryParameter("songmid"))
        assertEquals("1", request.requestUrl?.queryParameter("nobase64"))
    }

    @Test
    fun wyLyricsParsesTranslationAndRomanization() = runBlocking {
        server.enqueue(
            jsonResponse(
                """
                    {
                      "code": 200,
                      "lrc": {"lyric": "[00:01.00]Hello\n[00:02.00]World"},
                      "tlyric": {"lyric": "[00:01.00]你好\n[00:02.00]世界"},
                      "romalrc": {"lyric": "[00:01.00]Halo\n[00:02.00]Worudo"}
                    }
                """.trimIndent(),
            ),
        )
        val source = WyMusicSource(
            httpClient = OkHttpClient(),
            lyricsBaseUrl = server.url("/lyric"),
        )

        val lyrics = source.lyrics(track(MusicSources.WY, "2163210456"))

        assertEquals("Halo", lyrics.lines[0].romanization)
        assertEquals("世界", lyrics.lines[1].translation)
        assertTrue(lyrics.hasRomanization)
        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/lyric", request.requestUrl?.encodedPath)
        assertEquals("2163210456", request.requestUrl?.queryParameter("id"))
    }

    @Test
    fun mgLyricsFetchesLrcUrlFromExtra() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("[00:01.00]尘埃\n[00:02.50]王菲"))
        val source = MgMusicSource(httpClient = OkHttpClient())
        val lrcUrl = server.url("/mg-lyric.lrc").toString()

        val lyrics = source.lyrics(
            track(MusicSources.MG, "1146717483", extra = mapOf("lrcUrl" to lrcUrl)),
        )

        assertEquals(listOf("尘埃", "王菲"), lyrics.lines.map { it.text })
        assertEquals(listOf(1_000L, 2_500L), lyrics.lines.map { it.timeMs })
        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/mg-lyric.lrc", request.requestUrl?.encodedPath)
    }

    private fun track(
        source: SourceId,
        id: String,
        extra: Map<String, String> = emptyMap(),
    ): MusicTrack = MusicTrack(
        id = TrackId(source, id),
        name = "小熊 (依然依然)",
        artist = "金志文",
        albumName = "Album",
        albumId = null,
        durationMs = 228_000L,
        coverUrl = null,
        qualities = listOf(AudioQuality.STANDARD_128),
        extra = extra,
    )

    private fun jsonResponse(body: String): MockResponse =
        MockResponse()
            .setResponseCode(200)
            .setHeader("Content-Type", "application/json")
            .setBody(body)

    private fun deflate(data: ByteArray): ByteArray {
        val deflater = Deflater()
        deflater.setInput(data)
        deflater.finish()
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(1024)
        try {
            while (!deflater.finished()) {
                val count = deflater.deflate(buffer)
                if (count > 0) output.write(buffer, 0, count)
            }
        } finally {
            deflater.end()
        }
        return output.toByteArray()
    }
}
