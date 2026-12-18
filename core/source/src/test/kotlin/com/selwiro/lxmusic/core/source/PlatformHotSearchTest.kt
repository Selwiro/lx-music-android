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

class PlatformHotSearchTest {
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
    fun kwHotSearchDecodesKeywordsAndBuildsRequest() = runBlocking {
        server.enqueue(jsonResponse("""
            {
              "status": "ok",
              "tagvalue": [
                {"key": "周杰伦"},
                {"key": "A &amp; B"},
                {"key": "周杰伦"}
              ]
            }
        """.trimIndent()))
        val source = KwMusicSource(
            httpClient = OkHttpClient(),
            hotSearchBaseUrl = server.url("/hotword.s"),
        )

        val words = source.hotSearch()

        assertEquals(listOf("周杰伦", "A & B"), words)
        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/hotword.s", request.requestUrl?.encodedPath)
        assertEquals("kwplayer_ar_9.3.0.1", request.requestUrl?.queryParameter("prod"))
        assertEquals("kwplayer_ar", request.requestUrl?.queryParameter("plat"))
        assertEquals("json", request.requestUrl?.queryParameter("rformat"))
    }

    @Test
    fun kgHotSearchFlattensKeywordGroups() = runBlocking {
        server.enqueue(jsonResponse("""
            {
              "status": 1,
              "errcode": 0,
              "data": {
                "list": [
                  {
                    "name": "热搜榜",
                    "keywords": [
                      {"keyword": "周杰伦"},
                      {"keyword": "晴天"}
                    ]
                  }
                ]
              }
            }
        """.trimIndent()))
        val source = KgMusicSource(
            httpClient = OkHttpClient(),
            hotSearchBaseUrl = server.url("/api/v3/search/hot_tab"),
        )

        val words = source.hotSearch()

        assertEquals(listOf("周杰伦", "晴天"), words)
        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/api/v3/search/hot_tab", request.requestUrl?.encodedPath)
        assertEquals("1005", request.requestUrl?.queryParameter("appid"))
        assertEquals("msearch.kugou.com", request.getHeader("x-router"))
        assertTrue(request.getHeader("user-agent").orEmpty().contains("Android9"))
    }

    @Test
    fun txHotSearchPostsHotkeyRequestAndParsesQueries() = runBlocking {
        server.enqueue(jsonResponse("""
            {
              "code": 0,
              "hotkey": {
                "code": 0,
                "data": {
                  "vec_hotkey": [
                    {"query": "周杰伦"},
                    {"query": "晴天"}
                  ]
                }
              }
            }
        """.trimIndent()))
        val source = TxMusicSource(
            httpClient = OkHttpClient(),
            hotSearchBaseUrl = server.url("/cgi-bin/musicu.fcg"),
        )

        val words = source.hotSearch()

        assertEquals(listOf("周杰伦", "晴天"), words)
        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("POST", request.method)
        assertEquals("/cgi-bin/musicu.fcg", request.requestUrl?.encodedPath)
        assertEquals("https://y.qq.com/portal/player.html", request.getHeader("Referer"))
        assertTrue(request.body.readUtf8().contains("GetHotkeyForQQMusicPC"))
    }

    @Test
    fun wyHotSearchReadsChartItems() = runBlocking {
        server.enqueue(jsonResponse("""
            {
              "code": 200,
              "data": {
                "itemList": [
                  {"searchWord": "周杰伦"},
                  {"searchWord": "晴天"}
                ]
              }
            }
        """.trimIndent()))
        val source = WyMusicSource(
            httpClient = OkHttpClient(),
            hotSearchBaseUrl = server.url("/api/search/chart/detail"),
        )

        val words = source.hotSearch()

        assertEquals(listOf("周杰伦", "晴天"), words)
        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/api/search/chart/detail", request.requestUrl?.encodedPath)
        assertEquals("HOT_SEARCH_SONG#@#", request.requestUrl?.queryParameter("id"))
        assertEquals("https://music.163.com/", request.getHeader("Referer"))
    }

    @Test
    fun mgHotSearchKeepsSongEntries() = runBlocking {
        server.enqueue(jsonResponse("""
            {
              "code": "000000",
              "data": {
                "hotwords": [
                  {
                    "hotwordList": [
                      {"word": "周杰伦", "resourceType": "song"},
                      {"word": "视频", "resourceType": "video"},
                      {"word": "晴天", "resourceType": "song"}
                    ]
                  }
                ]
              }
            }
        """.trimIndent()))
        val source = MgMusicSource(
            httpClient = OkHttpClient(),
            hotSearchBaseUrl = server.url("/music_search/v3/search/hotword"),
        )

        val words = source.hotSearch()

        assertEquals(listOf("周杰伦", "晴天"), words)
        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/music_search/v3/search/hotword", request.requestUrl?.encodedPath)
    }

    private fun jsonResponse(body: String): MockResponse =
        MockResponse()
            .setResponseCode(200)
            .setHeader("Content-Type", "application/json")
            .setBody(body)
}
