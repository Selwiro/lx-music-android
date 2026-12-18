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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val commandMutex = Mutex()
    private var playbackQueue = PlaybackQueue()
    private var autoAdvanceJob: Job? = null
    private var progressJob: Job? = null
    private var mediaController: MediaController? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                _state.update { it.copy(isPreparing = false) }
            } else if (playbackState == Player.STATE_ENDED) {
                _state.update { it.copy(isPreparing = false) }
                scheduleAutoAdvance()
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

    override suspend fun play(track: MusicTrack, queue: List<MusicTrack>) {
        cancelAutoAdvance()
        commandMutex.withLock {
            val effectiveQueue = when {
                queue.isEmpty() -> listOf(track)
                queue.any { it.id == track.id } -> queue
                else -> queue + track
            }
            val startIndex = effectiveQueue
                .indexOfFirst { it.id == track.id }
                .coerceAtLeast(0)
            playbackQueue.replaceQueue(effectiveQueue, startIndex)
            playCurrentLocked(throwOnError = true)
        }
    }

    override suspend fun playAt(index: Int) {
        cancelAutoAdvance()
        commandMutex.withLock {
            if (playbackQueue.jumpTo(index)) {
                playCurrentLocked(throwOnError = false)
            }
        }
    }

    override suspend fun playNext() {
        cancelAutoAdvance()
        commandMutex.withLock {
            if (playbackQueue.advance(automatic = false) != null) {
                playCurrentLocked(throwOnError = false)
            }
        }
    }

    override suspend fun playPrevious() {
        cancelAutoAdvance()
        commandMutex.withLock {
            if (playbackQueue.retreat() != null) {
                playCurrentLocked(throwOnError = false)
            }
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

    override suspend fun toggleShuffle() {
        commandMutex.withLock {
            playbackQueue.toggleShuffle()
            _state.update { it.withQueueState(playbackQueue) }
        }
    }

    override suspend fun cycleRepeatMode() {
        commandMutex.withLock {
            playbackQueue.cycleRepeatMode()
            _state.update { it.withQueueState(playbackQueue) }
        }
    }

    override suspend fun stop() {
        cancelAutoAdvance()
        commandMutex.withLock {
            withContext(Dispatchers.Main.immediate) {
                mediaController?.let { controller ->
                    controller.stop()
                    controller.clearMediaItems()
                }
            }
            playbackQueue = PlaybackQueue()
            _state.value = PlaybackState()
        }
    }

    private suspend fun playCurrentLocked(throwOnError: Boolean) {
        val track = playbackQueue.currentTrack ?: run {
            if (throwOnError) throw TrackPlaybackException("Playback queue is empty")
            return
        }
        _state.update {
            it.withQueueState(playbackQueue).copy(
                currentTrack = track,
                isPlaying = false,
                isPreparing = true,
                errorMessage = null,
                positionMs = 0L,
                durationMs = track.durationMs.coerceAtLeast(0L),
            )
        }
        try {
            withContext(Dispatchers.Main.immediate) {
                mediaController?.pause()
            }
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
            if (throwOnError) {
                throw error as? TrackPlaybackException
                    ?: TrackPlaybackException(error.message ?: "Unable to play", error)
            }
        }
    }

    private fun scheduleAutoAdvance() {
        if (playbackQueue.tracks.isEmpty()) return
        autoAdvanceJob?.cancel()
        autoAdvanceJob = scope.launch {
            commandMutex.withLock {
                if (playbackQueue.repeatMode == RepeatMode.ONE) {
                    replayCurrentLocked()
                } else if (playbackQueue.advance(automatic = true) != null) {
                    playCurrentLocked(throwOnError = false)
                }
            }
        }
    }

    private suspend fun replayCurrentLocked() {
        val controller = mediaController ?: return
        val track = playbackQueue.currentTrack ?: return
        withContext(Dispatchers.Main.immediate) {
            if (controller.currentMediaItem == null) return@withContext
            controller.seekTo(0)
            controller.play()
        }
        _state.update {
            it.withQueueState(playbackQueue).copy(
                currentTrack = track,
                isPreparing = false,
                errorMessage = null,
            )
        }
    }

    private fun cancelAutoAdvance() {
        autoAdvanceJob?.cancel()
        autoAdvanceJob = null
    }

    private fun PlaybackState.withQueueState(queue: PlaybackQueue): PlaybackState =
        copy(
            queue = queue.tracks,
            currentIndex = queue.currentIndex,
            repeatMode = queue.repeatMode,
            shuffleEnabled = queue.shuffleEnabled,
        )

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
            startProgressUpdates(controller)
            controller
        }

    private fun startProgressUpdates(controller: MediaController) {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                _state.update { current ->
                    if (current.isPreparing) {
                        current
                    } else {
                        val mediaDuration = controller.duration
                        current.copy(
                            positionMs = controller.currentPosition.coerceAtLeast(0L),
                            durationMs = if (mediaDuration > 0L) {
                                mediaDuration
                            } else {
                                current.durationMs
                            },
                        )
                    }
                }
                delay(500L)
            }
        }
    }
}
