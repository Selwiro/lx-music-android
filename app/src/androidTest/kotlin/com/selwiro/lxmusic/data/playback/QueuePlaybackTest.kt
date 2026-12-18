package com.selwiro.lxmusic.data.playback

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.selwiro.lxmusic.MainActivity
import com.selwiro.lxmusic.core.source.AudioQuality
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.TrackId
import com.selwiro.lxmusic.data.source.CustomSourceRepository
import com.selwiro.lxmusic.data.source.FileCustomSourceStore
import com.selwiro.lxmusic.playback.PlaybackService
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class QueuePlaybackTest {
    @Test
    fun autoAdvancesFromFirstToSecondQueueItem() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }
        NotificationManagerCompat.from(context).cancelAll()

        val server = MockWebServer()
        server.start()
        val directory = File(context.cacheDir, "queue-test-${UUID.randomUUID()}")
        val repository = CustomSourceRepository(
            store = FileCustomSourceStore(directory),
            context = context,
        )
        var controller: MediaTrackPlaybackController? = null
        try {
            val audio = readAsset(context, "smoke_tone.wav")
            repeat(2) {
                server.enqueue(
                    MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Type", "audio/wav")
                        .setBody(Buffer().write(audio)),
                )
            }
            val info = repository.importScript(scriptFor(server.url("/audio.wav").toString()))
            val active = repository.setActive(info.id)
            assertNull(active.errorMessage)

            val first = track("118990", "发如雪")
            val second = track("118991", "晴天")
            ActivityScenario.launch(MainActivity::class.java).use {
                val playbackController = MediaTrackPlaybackController(context, repository)
                controller = playbackController
                playbackController.play(first, listOf(first, second))

                assertTrue(
                    "First queue item did not play: ${playbackController.state.value}",
                    waitUntil { playbackController.state.value.isPlaying },
                )
                assertTrue(
                    "Playback did not auto-advance: ${playbackController.state.value}",
                    waitUntil(timeoutMs = 15_000L) {
                        playbackController.state.value.currentIndex == 1 &&
                            playbackController.state.value.isPlaying
                    },
                )
                val state = playbackController.state.value
                assertEquals(2, state.queue.size)
                assertEquals(second, state.currentTrack)
                assertEquals(RepeatMode.OFF, state.repeatMode)

                playbackController.stop()
                assertTrue(waitUntil { playbackController.state.value.currentTrack == null })
            }
            assertTrue(server.requestCount >= 2)
        } finally {
            runCatching { controller?.stop() }
            runCatching { repository.remove(repository.list().firstOrNull()?.id.orEmpty()) }
            runCatching { context.stopService(Intent(context, PlaybackService::class.java)) }
            NotificationManagerCompat.from(context).cancelAll()
            server.shutdown()
            directory.deleteRecursively()
        }
    }

    private fun readAsset(context: Context, name: String): ByteArray =
        context.assets.open(name).use { it.readBytes() }

    private fun scriptFor(audioUrl: String): String = """
        /**
         * @name Queue Test Source
         * @version 1.0.0
         */
        const { EVENT_NAMES, on, send } = globalThis.lx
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
        on(EVENT_NAMES.request, ({ source, action }) => {
          if (source !== 'kw' || action !== 'musicUrl') {
            return Promise.reject(new Error('unexpected request'))
          }
          return Promise.resolve('$audioUrl')
        })
    """.trimIndent()

    private fun track(songmid: String, name: String): MusicTrack = MusicTrack(
        id = TrackId(MusicSources.KW, songmid),
        name = name,
        artist = "周杰伦",
        albumName = "测试专辑",
        albumId = null,
        durationMs = 60_000L,
        coverUrl = null,
        qualities = listOf(AudioQuality.STANDARD_128),
    )

    private fun waitUntil(
        timeoutMs: Long = 10_000L,
        condition: () -> Boolean,
    ): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(100)
        }
        return condition()
    }
}
