package com.selwiro.lxmusic.data.playback

import com.selwiro.lxmusic.core.source.MusicTrack
import kotlinx.coroutines.flow.StateFlow

data class PlaybackState(
    val currentTrack: MusicTrack? = null,
    val isPlaying: Boolean = false,
    val isPreparing: Boolean = false,
    val errorMessage: String? = null,
)

interface TrackPlaybackController {
    val state: StateFlow<PlaybackState>

    suspend fun play(track: MusicTrack)

    suspend fun togglePlayPause()

    suspend fun stop()
}

class TrackPlaybackException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
