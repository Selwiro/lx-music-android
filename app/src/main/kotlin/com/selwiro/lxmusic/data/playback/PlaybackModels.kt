package com.selwiro.lxmusic.data.playback

import com.selwiro.lxmusic.core.source.AudioQuality
import com.selwiro.lxmusic.core.source.MusicTrack
import kotlinx.coroutines.flow.StateFlow

data class PlaybackState(
    val currentTrack: MusicTrack? = null,
    val queue: List<MusicTrack> = emptyList(),
    val currentIndex: Int = -1,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val shuffleEnabled: Boolean = false,
    val isPlaying: Boolean = false,
    val isPreparing: Boolean = false,
    val errorMessage: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

enum class RepeatMode {
    OFF,
    ALL,
    ONE;

    fun next(): RepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }
}

interface TrackPlaybackController {
    val state: StateFlow<PlaybackState>

    suspend fun play(track: MusicTrack, queue: List<MusicTrack>)

    suspend fun playAt(index: Int)

    suspend fun playNext()

    suspend fun playPrevious()

    suspend fun togglePlayPause()

    suspend fun toggleShuffle()

    suspend fun cycleRepeatMode()

    suspend fun stop()

    suspend fun appendToQueue(track: MusicTrack) = Unit

    suspend fun playNextInQueue(track: MusicTrack) = Unit

    fun setPreferredQuality(quality: AudioQuality?) = Unit
}

class TrackPlaybackException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
