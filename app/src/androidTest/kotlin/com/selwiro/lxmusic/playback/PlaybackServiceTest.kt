package com.selwiro.lxmusic.playback

import android.Manifest
import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.selwiro.lxmusic.MainActivity
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class PlaybackServiceTest {
    @Test
    fun playbackContinuesInBackgroundWithMediaNotificationAndPauseResume() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }
        NotificationManagerCompat.from(context).cancelAll()

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val token = SessionToken(
                context,
                ComponentName(context, PlaybackService::class.java),
            )
            val controllerFuture = onMain {
                MediaController.Builder(context, token).buildAsync()
            }
            val mediaController = controllerFuture.get(5, TimeUnit.SECONDS)

            try {
                val mediaItem = MediaItem.Builder()
                    .setUri(SMOKE_TONE_URI)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(SMOKE_TONE_TITLE)
                            .setArtist("LX Music")
                            .build(),
                    )
                    .build()
                onMain {
                    mediaController.setMediaItem(mediaItem)
                    mediaController.prepare()
                    mediaController.play()
                }
                assertTrue("Playback did not start", waitUntil { isPlaying(mediaController) })

                val device = UiDevice.getInstance(instrumentation)
                device.pressHome()
                assertTrue(
                    "Playback did not continue after leaving the app",
                    waitUntil { isPlaying(mediaController) },
                )

                val notification = waitForMediaNotification(context)
                assertNotNull("Media notification was not posted", notification)
                assertTrue(
                    "Media notification did not expose playback actions",
                    notification!!.notification.actions?.isNotEmpty() == true,
                )

                onMain { mediaController.pause() }
                assertTrue("Playback did not pause", waitUntil { !isPlaying(mediaController) })
                onMain { mediaController.play() }
                assertTrue(
                    "Playback did not resume",
                    waitUntil { isPlaying(mediaController) },
                )

                onMain {
                    mediaController.stop()
                    mediaController.clearMediaItems()
                }
            } finally {
                onMain { mediaController.release() }
            }
        }

        NotificationManagerCompat.from(context).cancelAll()
        context.stopService(Intent(context, PlaybackService::class.java))
    }

    private fun waitForMediaNotification(context: Context): android.service.notification.StatusBarNotification? {
        var result: android.service.notification.StatusBarNotification? = null
        waitUntil {
            result = NotificationManagerCompat.from(context)
                .activeNotifications
                .firstOrNull { statusBarNotification ->
                    statusBarNotification.packageName == context.packageName &&
                        statusBarNotification.notification.extras
                            .getCharSequence(Notification.EXTRA_TITLE)
                            ?.toString() == SMOKE_TONE_TITLE
                }
            result != null
        }
        return result
    }

    private fun isPlaying(controller: MediaController): Boolean =
        onMain { controller.isPlaying }

    private fun <T> onMain(block: () -> T): T {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var result: Any? = null
        var failure: Throwable? = null
        instrumentation.runOnMainSync {
            try {
                result = block()
            } catch (error: Throwable) {
                failure = error
            }
        }
        failure?.let { throw it }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }

    private fun waitUntil(
        timeoutMs: Long = 8_000L,
        condition: () -> Boolean,
    ): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(100)
        }
        return condition()
    }

    companion object {
        private const val SMOKE_TONE_URI = "asset:///smoke_tone.wav"
        private const val SMOKE_TONE_TITLE = "M0 Smoke Tone"
    }
}
