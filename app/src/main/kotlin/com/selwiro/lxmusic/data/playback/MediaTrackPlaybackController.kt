package com.selwiro.lxmusic.data.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.data.source.CustomSourceRepository
import com.selwiro.lxmusic.playback.PlaybackService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.Executor
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Singleton
class MediaTrackPlaybackController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val customSourceRepository: CustomSourceRepository,
) : TrackPlaybackController {
    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private var mediaController: MediaController? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED) {
                _state.update { it.copy(isPreparing = false) }
            }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            _state.update {
                it.copy(
                    isPreparing = false,
                    isPlaying = false,
                    errorMessage = error.message ?: "Playback failed",
                )
            }
        }
    }

    override suspend fun play(track: MusicTrack) {
        _state.update {
            it.copy(
                currentTrack = track,
                isPlaying = false,
                isPreparing = true,
                errorMessage = null,
            )
        }
        try {
            val activeSource = customSourceRepository.activeState()
            val capabilities = activeSource.capabilities
                ?: throw TrackPlaybackException(
                    activeSource.errorMessage ?: "No active custom source",
                )
            val request = TrackPlaybackRequestFactory.create(track, capabilities)
            val url = customSourceRepository.resolveMusicUrl(
                source = request.source,
                quality = request.quality,
                musicInfo = request.musicInfo,
            )
            val controller = ensureController()
            withContext(Dispatchers.Main.immediate) {
                controller.setMediaItem(
                    MediaItem.Builder()
                        .setUri(url)
                        .setMediaMetadata(
                            MediaMetadata.Builder()
                                .setTitle(track.name)
                                .setArtist(track.artist)
                                .setAlbumTitle(track.albumName)
                                .build(),
                        )
                        .build(),
                )
                controller.prepare()
                controller.play()
            }
            _state.update { it.copy(isPreparing = false) }
        } catch (error: CancellationException) {
            _state.update { it.copy(isPreparing = false) }
            throw error
        } catch (error: Exception) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isPreparing = false,
                    errorMessage = error.message ?: "Unable to play",
                )
            }
            throw error as? TrackPlaybackException
                ?: TrackPlaybackException(error.message ?: "Unable to play", error)
        }
    }

    override suspend fun togglePlayPause() {
        withContext(Dispatchers.Main.immediate) {
            val controller = mediaController ?: return@withContext
            if (controller.currentMediaItem == null) return@withContext
            runCatching {
                if (controller.isPlaying) {
                    controller.pause()
                } else {
                    if (controller.playbackState == Player.STATE_ENDED) {
                        controller.seekTo(0)
                    }
                    controller.play()
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(errorMessage = error.message ?: "Playback control failed")
                }
            }
        }
    }

    override suspend fun stop() {
        withContext(Dispatchers.Main.immediate) {
            val controller = mediaController ?: return@withContext
            controller.stop()
            controller.clearMediaItems()
            _state.value = PlaybackState()
        }
    }

    private suspend fun ensureController(): MediaController =
        withContext(Dispatchers.Main.immediate) {
            mediaController?.let { return@withContext it }
            val token = SessionToken(
                context,
                ComponentName(context, PlaybackService::class.java),
            )
            val future = MediaController.Builder(context, token).buildAsync()
            val controller = suspendCancellableCoroutine<MediaController> { continuation ->
                future.addListener(
                    {
                        try {
                            continuation.resume(future.get())
                        } catch (error: Exception) {
                            continuation.resumeWithException(error)
                        }
                    },
                    Executor { it.run() },
                )
                continuation.invokeOnCancellation { future.cancel(false) }
            }
            controller.addListener(playerListener)
            mediaController = controller
            controller
        }
}
