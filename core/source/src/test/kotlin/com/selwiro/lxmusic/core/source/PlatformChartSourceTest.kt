package com.selwiro.lxmusic.core.source

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class PlatformChartSourceTest {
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
    fun kwChartParsesTracksAndRequest() = runBlocking {
        server.enqueue(jsonResponse(KW_FIXTURE))
        val source = KwMusicSource(
            httpClient = OkHttpClient(),
            chartBaseUrl = server.url("/ksong.s"),
        )

        val charts = source.charts()
        val tracks = source.chartSongs("16", limit = 3)

        assertTrue(charts.any { it.id == "16" && it.name == "热歌榜" })
        assertEquals(2, tracks.size)
        val track = tracks.first()
        assertEquals(TrackId(MusicSources.KW, "668801544"), track.id)
        assertEquals("慌啥子嘛 (赵本山版)", track.name)
        assertEquals("赵本山、小王", track.artist)
        assertEquals("慌啥子嘛 (赵本山版)", track.albumName)
        assertEquals("107468365", track.albumId)
        assertEquals(210_000L, track.durationMs)
        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/ksong.s", request.requestUrl?.encodedPath)
        assertEquals("16", request.requestUrl?.queryParameter("id"))
        assertEquals("3", request.requestUrl?.queryParameter("rn"))
        assertEquals("bang", request.requestUrl?.queryParameter("type"))
    }

    @Test
    fun kgChartParsesTracksAndRequest() = runBlocking {
        server.enqueue(jsonResponse(KG_FIXTURE))
        val source = KgMusicSource(
            httpClient = OkHttpClient(),
            chartBaseUrl = server.url("/api/v3/rank/song"),
        )

        val charts = source.charts()
        val tracks = source.chartSongs("8888", limit = 3)

        assertTrue(charts.any { it.id == "8888" })
        val track = tracks.single()
        assertEquals(TrackId(MusicSources.KG, "123456"), track.id)
        assertEquals("小熊 (依然依然)", track.name)
        assertEquals("金志文", track.artist)
        assertEquals("专辑名", track.albumName)
        assertEquals("217907363", track.albumId)
        assertEquals(228_000L, track.durationMs)
        assertEquals("HASH_128", track.extra["hash"])
        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/api/v3/rank/song", request.requestUrl?.encodedPath)
        assertEquals("8888", request.requestUrl?.queryParameter("rankid"))
        assertEquals("3", request.requestUrl?.queryParameter("pagesize"))
    }

    @Test
    fun txChartParsesTracksAndPostsToplistRequest() = runBlocking {
        server.enqueue(jsonResponse(TX_FIXTURE))
        val source = TxMusicSource(
            httpClient = OkHttpClient(),
            chartBaseUrl = server.url("/cgi-bin/musicu.fcg"),
        )

        val charts = source.charts()
        val tracks = source.chartSongs("26", limit = 3)

        assertTrue(charts.any { it.id == "26" && it.name == "热歌榜" })
        val track = tracks.single()
        assertEquals(TrackId(MusicSources.TX, "TXMID"), track.id)
        assertEquals("TX Chart Song", track.name)
        assertEquals("Singer X", track.artist)
        assertEquals("TX Album", track.albumName)
        assertEquals("ALBUMID", track.albumId)
        assertEquals(210_000L, track.durationMs)
        assertEquals("MEDIA", track.extra["strMediaMid"])
        assertEquals("ALBUMID", track.extra["albumMid"])
        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("POST", request.method)
        assertEquals("/cgi-bin/musicu.fcg", request.requestUrl?.encodedPath)
        val body = request.body.readUtf8()
        assertTrue(body.contains("musicToplist.ToplistInfoServer"))
        assertTrue(body.contains("\"topid\":26"))
    }

    @Test
    fun wyChartParsesPlaylistDetail() = runBlocking {
        server.enqueue(jsonResponse(WY_FIXTURE))
        val source = WyMusicSource(
            httpClient = OkHttpClient(),
            chartBaseUrl = server.url("/api/playlist/detail"),
        )

        val charts = source.charts()
        val tracks = source.chartSongs("3778678", limit = 3)

        assertTrue(charts.any { it.id == "3778678" && it.name == "热歌榜" })
        val track = tracks.single()
        assertEquals(TrackId(MusicSources.WY, "2163210456"), track.id)
        assertEquals("两 难", track.name)
        assertEquals("加木", track.artist)
        assertEquals("两 难", track.albumName)
        assertEquals("198353564", track.albumId)
        assertEquals(238_698L, track.durationMs)
        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/api/playlist/detail", request.requestUrl?.encodedPath)
        assertEquals("3778678", request.requestUrl?.queryParameter("id"))
    }

    @Test
    fun mgChartParsesColumnContentsAndDuration() = runBlocking {
        server.enqueue(jsonResponse(MG_FIXTURE))
        val source = MgMusicSource(
            httpClient = OkHttpClient(),
            chartBaseUrl = server.url("/MIGUM2.0/v1.0/content/querycontentbyId.do"),
        )

        val charts = source.charts()
        val tracks = source.chartSongs("27553319", limit = 3)

        assertTrue(charts.any { it.id == "27553319" })
        val track = tracks.single()
        assertEquals(TrackId(MusicSources.MG, "1146717483"), track.id)
        assertEquals("尘埃", track.name)
        assertEquals("王菲", track.artist)
        assertEquals("是名王菲", track.albumName)
        assertEquals("1146717365", track.albumId)
        assertEquals(281_000L, track.durationMs)
        assertEquals("69098400002", track.extra["copyrightId"])
        assertEquals("https://example.test/cover.jpg", track.coverUrl)
        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals(
            "/MIGUM2.0/v1.0/content/querycontentbyId.do",
            request.requestUrl?.encodedPath,
        )
        assertEquals("27553319", request.requestUrl?.queryParameter("columnId"))
    }

    private fun jsonResponse(body: String): MockResponse =
        MockResponse()
            .setResponseCode(200)
            .setHeader("Content-Type", "application/json")
            .setBody(body)

    companion object {
        private val KW_FIXTURE = """
            {
              "name": "热歌榜",
              "musiclist": [
                {
                  "id": "668801544",
                  "name": "慌啥子嘛 (赵本山版)",
                  "artist": "赵本山 & 小王",
                  "album": "慌啥子嘛 (赵本山版)",
                  "albumid": "107468365",
                  "duration": "1",
                  "song_duration": "210",
                  "pic": "https://example.test/kw.jpg"
                },
                {
                  "id": "2",
                  "name": "Second",
                  "artist": "Artist",
                  "album": "Album",
                  "duration": "100"
                }
              ]
            }
        """.trimIndent()

        private val KG_FIXTURE = """
            {
              "errcode": 0,
              "data": {
                "total": 500,
                "info": [
                  {
                    "audio_id": "123456",
                    "hash": "HASH_128",
                    "songname": "小熊 (依然依然)",
                    "authors": [{"author_name": "金志文"}],
                    "remark": "专辑名",
                    "album_id": "217907363",
                    "duration": 228
                  }
                ]
              }
            }
        """.trimIndent()

        private val TX_FIXTURE = """
            {
              "code": 0,
              "toplist": {
                "code": 0,
                "data": {
                  "songInfoList": [
                    {
                      "mid": "TXMID",
                      "id": 123,
                      "title": "TX Chart Song",
                      "interval": 210,
                      "singer": [{"name": "Singer X", "mid": "SMID"}],
                      "album": {"name": "TX Album", "mid": "ALBUMID"},
                      "file": {
                        "media_mid": "MEDIA",
                        "size_128mp3": 1,
                        "size_320mp3": 2,
                        "size_flac": 3
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        private val WY_FIXTURE = """
            {
              "code": 200,
              "result": {
                "tracks": [
                  {
                    "id": 2163210456,
                    "name": "两 难",
                    "duration": 238698,
                    "artists": [{"name": "加木"}],
                    "album": {
                      "id": 198353564,
                      "name": "两 难",
                      "picUrl": "https://example.test/wy.jpg"
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        private val MG_FIXTURE = """
            {
              "code": "000000",
              "columnInfo": {
                "contents": [
                  {
                    "objectInfo": {
                      "songId": "1146717483",
                      "songName": "尘埃",
                      "singer": "王菲",
                      "album": "是名王菲",
                      "albumId": "1146717365",
                      "length": "00:04:41",
                      "copyrightId": "69098400002",
                      "lrcUrl": "https://example.test/lyric.lrc",
                      "albumImgs": [
                        {"imgSizeType": "02", "img": "https://example.test/cover.jpg"}
                      ]
                    }
                  }
                ]
              }
            }
        """.trimIndent()
    }
}
