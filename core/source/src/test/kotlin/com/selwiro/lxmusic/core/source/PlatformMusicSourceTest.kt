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

class PlatformMusicSourceTest {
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
    fun kgSourceBuildsRequestAndParsesTrackAndGroupData() = runBlocking {
        server.enqueue(jsonResponse(KG_FIXTURE))
        val source = KgMusicSource(
            httpClient = OkHttpClient(),
            baseUrl = server.url("/song_search_v2"),
        )

        val page = source.searchMusic(query = "周杰伦", page = 2, limit = 2)

        assertEquals(MusicSources.KG, page.source)
        assertEquals(5, page.total)
        assertEquals(2, page.items.size)
        val first = page.items[0]
        assertEquals(TrackId(MusicSources.KG, "1001"), first.id)
        assertEquals("Song A Live", first.name)
        assertEquals("A、B", first.artist)
        assertEquals("Album & More", first.albumName)
        assertEquals(180_000L, first.durationMs)
        assertEquals(listOf(AudioQuality.HIGH_320, AudioQuality.STANDARD_128), first.qualities)
        assertEquals("ABC", first.extra["hash"])
        assertEquals("Song B", page.items[1].name)
        assertEquals(listOf(AudioQuality.STANDARD_128), page.items[1].qualities)

        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/song_search_v2", request.requestUrl?.encodedPath)
        assertEquals("周杰伦", request.requestUrl?.queryParameter("keyword"))
        assertEquals("2", request.requestUrl?.queryParameter("page"))
        assertEquals("2", request.requestUrl?.queryParameter("pagesize"))
    }

    @Test
    fun mgSourceSignsRequestAndParsesNestedResults() = runBlocking {
        server.enqueue(jsonResponse(MG_FIXTURE))
        val source = MgMusicSource(
            httpClient = OkHttpClient(),
            baseUrl = server.url("/music_search/v3/search/searchAll"),
        )

        val page = source.searchMusic(query = "周杰伦", page = 1, limit = 2)

        assertEquals(MusicSources.MG, page.source)
        assertEquals(1, page.total)
        val track = page.items.single()
        assertEquals(TrackId(MusicSources.MG, "1140505222"), track.id)
        assertEquals("圣诞星", track.name)
        assertEquals("周杰伦", track.artist)
        assertEquals("圣诞星", track.albumName)
        assertEquals("1140505221", track.albumId)
        assertEquals(182_000L, track.durationMs)
        assertEquals("60054704965", track.extra["copyrightId"])
        assertEquals(
            listOf(
                AudioQuality.FLAC_24BIT,
                AudioQuality.FLAC,
                AudioQuality.HIGH_320,
                AudioQuality.STANDARD_128,
            ),
            track.qualities,
        )
        assertEquals("https://d.musicapp.migu.cn/data/oss/pic.webp", track.coverUrl)
        assertEquals(
            "https://example.test/l.lrc",
            track.extra["lrcUrl"],
        )

        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/music_search/v3/search/searchAll", request.requestUrl?.encodedPath)
        assertEquals("周杰伦", request.requestUrl?.queryParameter("text"))
        assertEquals("1", request.requestUrl?.queryParameter("pageNo"))
        assertEquals("2", request.requestUrl?.queryParameter("pageSize"))
        assertTrue(request.getHeader("sign").orEmpty().matches(Regex("[0-9a-f]{32}")))
        assertTrue(request.getHeader("deviceId").orEmpty().isNotBlank())
        assertTrue(request.getHeader("timestamp").orEmpty().isNotBlank())
    }

    @Test
    fun wySourceReadsPaginatedResults() = runBlocking {
        server.enqueue(jsonResponse(WY_FIXTURE))
        val source = WyMusicSource(
            httpClient = OkHttpClient(),
            baseUrl = server.url("/api/search/get/web"),
        )

        val page = source.searchMusic(query = "周杰伦", page = 2, limit = 2)

        assertEquals(MusicSources.WY, page.source)
        assertEquals(276, page.total)
        val track = page.items.single()
        assertEquals(TrackId(MusicSources.WY, "509781655"), track.id)
        assertEquals("Song W", track.name)
        assertEquals("A、B", track.artist)
        assertEquals("Album W", track.albumName)
        assertEquals("777", track.albumId)
        assertEquals(238_698L, track.durationMs)
        assertEquals(4, track.qualities.size)

        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/api/search/get/web", request.requestUrl?.encodedPath)
        assertEquals("周杰伦", request.requestUrl?.queryParameter("s"))
        assertEquals("2", request.requestUrl?.queryParameter("limit"))
        assertEquals("2", request.requestUrl?.queryParameter("offset"))
        assertEquals("1", request.requestUrl?.queryParameter("type"))
        assertEquals("https://music.163.com/", request.getHeader("Referer"))
    }

    @Test
    fun txSourceSignsRequestAndParsesSearchServiceResponse() = runBlocking {
        server.enqueue(jsonResponse(TX_FIXTURE))
        val source = TxMusicSource(
            httpClient = OkHttpClient(),
            baseUrl = server.url("/cgi-bin/musics.fcg"),
        )

        val page = source.searchMusic(query = "周杰伦", page = 1, limit = 2)

        assertEquals(MusicSources.TX, page.source)
        assertEquals(9, page.total)
        val track = page.items.single()
        assertEquals(TrackId(MusicSources.TX, "TXMID"), track.id)
        assertEquals("TX Song", track.name)
        assertEquals("Singer X", track.artist)
        assertEquals("TX Album", track.albumName)
        assertEquals("ALBUMID", track.albumId)
        assertEquals(210_000L, track.durationMs)
        assertEquals("MEDIA", track.extra["strMediaMid"])
        assertEquals("ALBUMID", track.extra["albumMid"])
        assertEquals("123", track.extra["songId"])
        assertEquals(
            listOf(AudioQuality.FLAC, AudioQuality.HIGH_320, AudioQuality.STANDARD_128),
            track.qualities,
        )
        assertEquals("https://y.gtimg.cn/music/photo_new/T002R500x500M000ALBUMID.jpg", track.coverUrl)

        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("POST", request.method)
        assertEquals("/cgi-bin/musics.fcg", request.requestUrl?.encodedPath)
        assertTrue(request.requestUrl?.queryParameter("sign").orEmpty().startsWith("zzc"))
        assertTrue(request.body.readUtf8().contains("周杰伦"))
    }

    @Test
    fun txSignerMatchesKnownZzcVector() {
        assertEquals(
            "zzcfd289f8e29duxr4kcugtolk6gscjssr9v0924a8bae",
            TxSearchSigner.sign("""{"hello":"world"}"""),
        )
    }

    private fun jsonResponse(body: String): MockResponse =
        MockResponse()
            .setResponseCode(200)
            .setHeader("Content-Type", "application/json")
            .setBody(body)

    companion object {
        private val KG_FIXTURE = """
            {
              "status": 1,
              "error_code": 0,
              "data": {
                "total": 5,
                "lists": [
                  {
                    "Audioid": "1001",
                    "FileHash": "ABC",
                    "OriSongName": "Song A",
                    "Suffix": "Live",
                    "Singers": [{"name": "A"}, {"name": "B"}],
                    "AlbumName": "Album &amp; More",
                    "AlbumID": "77",
                    "Duration": 180,
                    "FileSize": 1,
                    "HQFileSize": 2,
                    "SQFileSize": 0,
                    "ResFileSize": 0,
                    "Grp": [
                      {
                        "Audioid": "1002",
                        "FileHash": "DEF",
                        "OriSongName": "Song B",
                        "Suffix": "",
                        "Singers": [{"name": "C"}],
                        "AlbumName": "Album B",
                        "AlbumID": "78",
                        "Duration": 200,
                        "FileSize": 1,
                        "HQFileSize": 0,
                        "SQFileSize": 0,
                        "ResFileSize": 0
                      },
                      {
                        "Audioid": "1001",
                        "FileHash": "ABC",
                        "OriSongName": "Song A",
                        "Suffix": "Live",
                        "Singers": [],
                        "AlbumName": "",
                        "AlbumID": "",
                        "Duration": 0,
                        "FileSize": 1
                      }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        private val MG_FIXTURE = """
            {
              "code": "000000",
              "resultNum": 1,
              "songResultData": {
                "totalCount": "1",
                "resultList": [[
                  {
                    "songId": "1140505222",
                    "copyrightId": "60054704965",
                    "name": "圣诞星",
                    "songName": "圣诞星",
                    "album": "圣诞星",
                    "albumId": "1140505221",
                    "duration": "182",
                    "singerList": [{"name": "周杰伦"}],
                    "img3": "/data/oss/pic.webp",
                    "lrcUrl": "https://example.test/l.lrc",
                    "audioFormats": [
                      {"formatType": "PQ"},
                      {"formatType": "HQ"},
                      {"formatType": "SQ"},
                      {"formatType": "ZQ24"}
                    ]
                  }
                ]]
              }
            }
        """.trimIndent()

        private val WY_FIXTURE = """
            {
              "code": 200,
              "result": {
                "songs": [
                  {
                    "id": 509781655,
                    "name": "Song W",
                    "duration": 238698,
                    "artists": [{"name": "A"}, {"name": "B"}],
                    "album": {"id": 777, "name": "Album W"}
                  }
                ],
                "songCount": 276
              }
            }
        """.trimIndent()

        private val TX_FIXTURE = """
            {
              "code": 0,
              "music.search.SearchCgiService": {
                "code": 0,
                "data": {
                  "body": {
                    "song": {
                      "list": [
                        {
                          "mid": "TXMID",
                          "id": 123,
                          "title": "TX Song",
                          "name": "TX Song",
                          "interval": 210,
                          "singer": [{"name": "Singer X", "mid": "SMID"}],
                          "album": {"name": "TX Album", "mid": "ALBUMID"},
                          "file": {
                            "media_mid": "MEDIA",
                            "size_128mp3": 1,
                            "size_320mp3": 2,
                            "size_flac": 3,
                            "size_hires": 0
                          }
                        }
                      ]
                    }
                  },
                  "meta": {"sum": 9}
                }
              }
            }
        """.trimIndent()
    }
}
