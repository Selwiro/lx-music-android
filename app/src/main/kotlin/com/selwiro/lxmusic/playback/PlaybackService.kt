package com.selwiro.lxmusic.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.selwiro.lxmusic.MainActivity
import com.selwiro.lxmusic.R
import com.selwiro.lxmusic.data.playback.TrackPlaybackController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(UnstableApi::class)
@AndroidEntryPoint
class PlaybackService : MediaSessionService() {
    @Inject
    lateinit var playbackController: TrackPlaybackController

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSession? = null
    private val previousCommand = SessionCommand(ACTION_PREVIOUS, Bundle.EMPTY)
    private val nextCommand = SessionCommand(ACTION_NEXT, Bundle.EMPTY)

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val availableSessionCommands =
                MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                    .buildUpon()
                    .add(previousCommand)
                    .add(nextCommand)
                    .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                .setAvailableSessionCommands(availableSessionCommands)
                .setMediaButtonPreferences(mediaButtonPreferences())
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                ACTION_PREVIOUS -> {
                    serviceScope.launch { playbackController.playPrevious() }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                ACTION_NEXT -> {
                    serviceScope.launch { playbackController.playNext() }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }

        override fun onMediaButtonEvent(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            mediaButtonIntent: Intent,
        ): Boolean {
            val keyEvent = mediaButtonIntent.keyEventOrNull()
            if (keyEvent != null) {
                val isNext = keyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_NEXT ||
                    keyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_SKIP_FORWARD
                val isPrevious = keyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS ||
                    keyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_SKIP_BACKWARD
                if (isNext || isPrevious) {
                    if (keyEvent.action == KeyEvent.ACTION_DOWN) {
                        serviceScope.launch {
                            if (isNext) {
                                playbackController.playNext()
                            } else {
                                playbackController.playPrevious()
                            }
                        }
                    }
                    return true
                }
            }
            return super.onMediaButtonEvent(session, controllerInfo, mediaButtonIntent)
        }
    }

    override fun onCreate() {
        super.onCreate()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .setCallback(sessionCallback)
            .setMediaButtonPreferences(mediaButtonPreferences())
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onDestroy() {
        serviceScope.cancel()
        mediaSession?.let { session ->
            session.player.release()
            session.release()
        }
        mediaSession = null
        super.onDestroy()
    }

    private fun mediaButtonPreferences(): List<CommandButton> = listOf(
        CommandButton.Builder(CommandButton.ICON_PREVIOUS)
            .setSessionCommand(previousCommand)
            .setDisplayName(getString(R.string.media_previous))
            .setSlots(CommandButton.SLOT_BACK)
            .build(),
        CommandButton.Builder(CommandButton.ICON_NEXT)
            .setSessionCommand(nextCommand)
            .setDisplayName(getString(R.string.media_next))
            .setSlots(CommandButton.SLOT_FORWARD)
            .build(),
    )

    @Suppress("DEPRECATION")
    private fun Intent.keyEventOrNull(): KeyEvent? =
        getParcelableExtra(Intent.EXTRA_KEY_EVENT) as? KeyEvent

    private companion object {
        const val ACTION_PREVIOUS = "com.selwiro.lxmusic.MEDIA_PREVIOUS"
        const val ACTION_NEXT = "com.selwiro.lxmusic.MEDIA_NEXT"
    }
}
