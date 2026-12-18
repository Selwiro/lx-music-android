package com.selwiro.lxmusic.core.script

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class LegacyScriptSourceTest {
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
    fun initializesAndResolvesMusicUrlThroughNativeHttpBridge() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"url":"https://cdn.example.test/audio/123.mp3"}"""),
        )
        val resolveUrl = server.url("/resolve")
        val script = """
            const { EVENT_NAMES, request, on, send } = globalThis.lx

            send(EVENT_NAMES.inited, {
              status: true,
              sources: {
                kw: {
                  type: 'music',
                  actions: ['musicUrl'],
                  qualitys: ['128k'],
                },
              },
            })

            on(EVENT_NAMES.request, ({ source, action, info }) => {
              if (source !== 'kw' || action !== 'musicUrl') {
                return Promise.reject(new Error('unsupported request'))
              }
              return new Promise((resolve, reject) => {
                request('$resolveUrl?mid=' + encodeURIComponent(info.musicInfo.songmid), {
                  method: 'get',
                  timeout: 5000,
                }, (error, response) => {
                  if (error) {
                    reject(error)
                    return
                  }
                  resolve(response.body.url)
                })
              })
            })
        """.trimIndent()

        LegacyScriptSource.open(
            context = InstrumentationRegistry.getInstrumentation().targetContext,
            descriptor = ScriptDescriptor(
                id = "test-source",
                name = "Test Source",
                version = "1.0.0",
                author = "LX Music tests",
                script = script,
            ),
        ).use { source ->
            val capabilities = source.initInfo.sources["kw"]
            assertNotNull(capabilities)
            assertEquals(listOf("musicUrl"), capabilities!!.actions)
            assertEquals(listOf("128k"), capabilities.qualities)

            val url = source.resolveMusicUrl(
                source = "kw",
                quality = "128k",
                musicInfo = buildJsonObject { put("songmid", "123") },
            )

            assertEquals("https://cdn.example.test/audio/123.mp3", url)
        }

        val request = server.takeRequest(5, TimeUnit.SECONDS)
        assertNotNull(request)
        assertEquals("GET", request!!.method)
        assertEquals("/resolve?mid=123", request.path)
    }

    @Test
    fun reportsScriptResolutionErrors() {
        val script = """
            const { EVENT_NAMES, on, send } = globalThis.lx

            send(EVENT_NAMES.inited, {
              status: true,
              sources: {
                kw: { type: 'music', actions: ['musicUrl'], qualitys: ['128k'] },
              },
            })

            on(EVENT_NAMES.request, () => Promise.reject(new Error('boom')))
        """.trimIndent()

        LegacyScriptSource.open(
            context = InstrumentationRegistry.getInstrumentation().targetContext,
            descriptor = ScriptDescriptor(
                id = "failing-source",
                name = "Failing Source",
                script = script,
            ),
        ).use { source ->
            try {
                source.resolveMusicUrl(
                    source = "kw",
                    quality = "128k",
                    musicInfo = buildJsonObject { put("songmid", "123") },
                )
                fail("Expected script resolution to fail")
            } catch (error: ScriptSourceException) {
                assertTrue(error.message.orEmpty().contains("boom"))
            }
        }
    }

    @Test
    fun timesOutWhenScriptNeverInitializes() {
        try {
            LegacyScriptSource.open(
                context = InstrumentationRegistry.getInstrumentation().targetContext,
                descriptor = ScriptDescriptor(
                    id = "silent-source",
                    name = "Silent Source",
                    script = "const noop = 1",
                ),
                initTimeoutMs = 200L,
            ).close()
            fail("Expected script initialization to time out")
        } catch (error: ScriptSourceException) {
            assertTrue(error.message.orEmpty().contains("Timed out"))
        }
    }
}
