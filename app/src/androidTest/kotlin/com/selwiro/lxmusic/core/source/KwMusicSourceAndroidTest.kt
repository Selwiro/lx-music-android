package com.selwiro.lxmusic.core.source

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KwMusicSourceAndroidTest {
    @Test
    fun searchResumesOnMainDispatcherWithoutReadingNetworkOnMainThread() =
        runBlocking {
            val server = MockWebServer()
            server.start()
            try {
                server.enqueue(
                    MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Type", "application/json")
                        .setBody(FIXTURE),
                )
                val source = KwMusicSource(
                    httpClient = OkHttpClient(),
                    baseUrl = server.url("/r.s"),
                )

                withContext(Dispatchers.Main.immediate) {
                    val page = source.searchMusic(query = "周杰伦", page = 1, limit = 1)

                    assertEquals(1, page.items.size)
                    assertEquals("发如雪", page.items.first().name)
                    assertEquals("周杰伦", page.items.first().artist)
                }
            } finally {
                server.shutdown()
            }
        }

    companion object {
        private val FIXTURE = """
            {
              "TOTAL": "1",
              "abslist": [
                {
                  "MUSICRID": "MUSIC_118990",
                  "SONGNAME": "发如雪",
                  "ARTIST": "周杰伦",
                  "ALBUM": "十一月的萧邦",
                  "ALBUMID": "14466",
                  "DURATION": "299",
                  "N_MINFO": "level:ff,bitrate:2000,format:flac,size:34.55Mb;level:p,bitrate:320,format:mp3,size:11.42Mb;level:h,bitrate:128,format:mp3,size:4.57Mb;"
                }
              ]
            }
        """.trimIndent()
    }
}
