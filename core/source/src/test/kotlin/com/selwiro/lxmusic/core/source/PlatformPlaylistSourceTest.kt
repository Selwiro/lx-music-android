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

class PlatformPlaylistSourceTest {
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
    fun kwRecommendedPlaylistAndSongsParse() = runBlocking {
        server.enqueue(jsonResponse(KW_LIST))
        server.enqueue(jsonResponse(KW_DETAIL))
        val source = KwMusicSource(
            httpClient = OkHttpClient(),
            playlistListBaseUrl = server.url("/list"),
            playlistDetailBaseUrl = server.url("/detail"),
        )

        val playlist = source.recommendedPlaylists(limit = 2).single()
        val tracks = source.playlistSongs(playlist.id, limit = 1)

        assertEquals("3676640706", playlist.id)
        assertEquals("开口即惊艳！好评如潮的神仙歌曲", playlist.name)
        assertEquals("夏末'微凉", playlist.author)
        assertEquals(261, playlist.trackCount)
        assertEquals("https://example.test/kw-playlist.jpg", playlist.coverUrl)
        assertEquals("爱情讯息", tracks.single().name)
        assertEquals("郭静", tracks.single().artist)
        assertEquals(280_000L, tracks.single().durationMs)
        val listRequest = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/list", listRequest.requestUrl?.encodedPath)
        assertEquals("2", listRequest.requestUrl?.queryParameter("rn"))
        assertEquals("hot", listRequest.requestUrl?.queryParameter("order"))
        val detailRequest = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/detail", detailRequest.requestUrl?.encodedPath)
        assertEquals("getlistinfo", detailRequest.requestUrl?.queryParameter("op"))
        assertEquals("1", detailRequest.requestUrl?.queryParameter("rn"))
    }

    @Test
    fun kgRecommendedPlaylistAndSongsParse() = runBlocking {
        server.enqueue(jsonResponse(KG_LIST))
        server.enqueue(jsonResponse(KG_DETAIL))
        val source = KgMusicSource(
            httpClient = OkHttpClient(),
            playlistListBaseUrl = server.url("/list"),
            playlistDetailBaseUrl = server.url("/detail"),
        )

        val playlist = source.recommendedPlaylists(limit = 2).single()
        val tracks = source.playlistSongs(playlist.id, limit = 1)

        assertEquals("9126490", playlist.id)
        assertEquals("测试歌单", playlist.name)
        assertEquals("测试用户", playlist.author)
        assertEquals(142, playlist.trackCount)
        assertEquals("金志文", tracks.single().artist)
        assertEquals("HASH_128", tracks.single().extra["hash"])
        val listRequest = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/list", listRequest.requestUrl?.encodedPath)
        val detailRequest = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/detail", detailRequest.requestUrl?.encodedPath)
        assertEquals("9126490", detailRequest.requestUrl?.queryParameter("specialid"))
    }

    @Test
    fun txRecommendedPlaylistAndSongsParse() = runBlocking {
        server.enqueue(jsonResponse(TX_LIST))
        server.enqueue(jsonResponse(TX_DETAIL))
        val source = TxMusicSource(
            httpClient = OkHttpClient(),
            playlistListBaseUrl = server.url("/list"),
            playlistDetailBaseUrl = server.url("/detail"),
        )

        val playlist = source.recommendedPlaylists(limit = 2).single()
        val tracks = source.playlistSongs(playlist.id, limit = 1)

        assertEquals("8427764649", playlist.id)
        assertEquals("海外爆火神曲·Internet Hits", playlist.name)
        assertEquals("欧美报刊亭", playlist.author)
        assertEquals(632, playlist.trackCount)
        assertEquals("TX 歌曲", tracks.single().name)
        assertEquals("MEDIA", tracks.single().extra["strMediaMid"])
        val listRequest = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/list", listRequest.requestUrl?.encodedPath)
        assertTrue(listRequest.requestUrl?.queryParameter("data")?.contains("\"titleid\":3") == true)
        val detailRequest = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/detail", detailRequest.requestUrl?.encodedPath)
        assertEquals("8427764649", detailRequest.requestUrl?.queryParameter("disstid"))
    }

    @Test
    fun wyRecommendedPlaylistAndSongsParse() = runBlocking {
        server.enqueue(jsonResponse(WY_LIST))
        server.enqueue(jsonResponse(WY_DETAIL))
        val source = WyMusicSource(
            httpClient = OkHttpClient(),
            playlistListBaseUrl = server.url("/list"),
            playlistDetailBaseUrl = server.url("/detail"),
        )

        val playlist = source.recommendedPlaylists(limit = 2).single()
        val tracks = source.playlistSongs(playlist.id, limit = 1)

        assertEquals("18480969427", playlist.id)
        assertEquals("秋日逃离", playlist.name)
        assertEquals("网易云音乐", playlist.author)
        assertEquals(24, playlist.trackCount)
        assertEquals("两 难", tracks.single().name)
        assertEquals(238_698L, tracks.single().durationMs)
        val listRequest = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/list", listRequest.requestUrl?.encodedPath)
        assertEquals("全部", listRequest.requestUrl?.queryParameter("cat"))
        assertEquals("2", listRequest.requestUrl?.queryParameter("limit"))
        val detailRequest = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/detail", detailRequest.requestUrl?.encodedPath)
        assertEquals("18480969427", detailRequest.requestUrl?.queryParameter("id"))
    }

    @Test
    fun mgRecommendedPlaylistAndSongsParse() = runBlocking {
        server.enqueue(jsonResponse(MG_LIST))
        server.enqueue(jsonResponse(MG_DETAIL))
        val source = MgMusicSource(
            httpClient = OkHttpClient(),
            playlistListBaseUrl = server.url("/list"),
            playlistDetailBaseUrl = server.url("/detail"),
        )

        val playlist = source.recommendedPlaylists(limit = 2).single()
        val tracks = source.playlistSongs(playlist.id, limit = 1)

        assertEquals("211267917", playlist.id)
        assertEquals("治愈 | 生活的答案不止是完美", playlist.name)
        assertEquals("尘埃", tracks.single().name)
        assertEquals("王菲", tracks.single().artist)
        assertEquals(281_000L, tracks.single().durationMs)
        assertEquals("69098400002", tracks.single().extra["copyrightId"])
        val listRequest = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/list", listRequest.requestUrl?.encodedPath)
        assertEquals("1000001672", listRequest.requestUrl?.queryParameter("tagId"))
        val detailRequest = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/detail", detailRequest.requestUrl?.encodedPath)
        assertEquals("211267917", detailRequest.requestUrl?.queryParameter("playlistId"))
    }

    private fun jsonResponse(body: String): MockResponse =
        MockResponse()
            .setResponseCode(200)
            .setHeader("Content-Type", "application/json")
            .setBody(body)

    companion object {
        private val KW_LIST = """
            {
              "code": 200,
              "data": {
                "total": 1,
                "data": [
                  {
                    "id": "3676640706",
                    "name": "开口即惊艳！好评如潮的神仙歌曲",
                    "uname": "夏末'微凉",
                    "total": "261",
                    "img": "https://example.test/kw-playlist.jpg"
                  }
                ]
              }
            }
        """.trimIndent()

        private val KW_DETAIL = """
            {
              "musiclist": [
                {
                  "id": "384997",
                  "name": "爱情讯息",
                  "artist": "郭静",
                  "album": "下一个天亮",
                  "albumid": "12345",
                  "duration": "280",
                  "formats": "MP3128|MP3H|ALFLAC",
                  "musicPic": "https://example.test/kw-song.jpg"
                }
              ]
            }
        """.trimIndent()

        private val KG_LIST = """
            {
              "plist": {
                "list": {
                  "total": 600,
                  "info": [
                    {
                      "specialid": 9126490,
                      "specialname": "测试歌单",
                      "username": "测试用户",
                      "songcount": 142,
                      "imgurl": "https://example.test/kg-playlist.jpg"
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        private val KG_DETAIL = """
            {
              "data": {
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

        private val TX_LIST = """
            {
              "code": 0,
              "playlist": {
                "code": 0,
                "data": {
                  "content": {
                    "total_cnt": 1,
                    "v_item": [
                      {
                        "basic": {
                          "tid": 8427764649,
                          "title": "海外爆火神曲·Internet Hits",
                          "song_cnt": 632,
                          "creator": {"nick": "欧美报刊亭"},
                          "cover": {"big_url": "https://example.test/tx-playlist.jpg"}
                        }
                      }
                    ]
                  }
                }
              }
            }
        """.trimIndent()

        private val TX_DETAIL = """
            {
              "code": 0,
              "subcode": 0,
              "cdlist": [
                {
                  "songlist": [
                    {
                      "id": 571673420,
                      "mid": "TXMID",
                      "name": "TX 歌曲",
                      "title": "TX 歌曲",
                      "interval": 210,
                      "singer": [{"name": "Singer X", "mid": "SMID"}],
                      "album": {"name": "TX 专辑", "mid": "ALBUMID"},
                      "file": {"media_mid": "MEDIA"}
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        private val WY_LIST = """
            {
              "code": 200,
              "playlists": [
                {
                  "id": 18480969427,
                  "name": "秋日逃离",
                  "creator": {"nickname": "网易云音乐"},
                  "trackCount": 24,
                  "coverImgUrl": "https://example.test/wy-playlist.jpg"
                }
              ]
            }
        """.trimIndent()

        private val WY_DETAIL = """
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
                      "picUrl": "https://example.test/wy-song.jpg"
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        private val MG_LIST = """
            {
              "code": "000000",
              "data": {
                "contentItemList": [
                  {
                    "template": "group1",
                    "itemList": [
                      {
                        "template": "ZJ-歌单宫格",
                        "title": "治愈 | 生活的答案不止是完美",
                        "actionUrl": "mgmusic://song-list-info?id=211267917&logId=gd211267917@90000002",
                        "imageUrl": "https://example.test/mg-playlist.webp",
                        "barList": [{"title": "134.8万"}]
                      }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        private val MG_DETAIL = """
            {
              "code": "000000",
              "data": {
                "songList": [
                  {
                    "songId": "1146717483",
                    "songName": "尘埃",
                    "singerList": [{"name": "王菲"}],
                    "album": "是名王菲",
                    "albumId": "1146717365",
                    "duration": 281,
                    "copyrightId": "69098400002",
                    "img1": "https://example.test/mg-song.jpg",
                    "lrcUrl": "https://example.test/lyric.lrc"
                  }
                ]
              }
            }
        """.trimIndent()
    }
}
