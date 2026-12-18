package com.selwiro.lxmusic.feature.player

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.selwiro.lxmusic.data.library.MusicLibraryRepository
import com.selwiro.lxmusic.data.playback.PlaybackState
import com.selwiro.lxmusic.data.playback.TrackPlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playbackController: TrackPlaybackController,
    private val libraryRepository: MusicLibraryRepository,
) : ViewModel() {
    val state: StateFlow<PlaybackState> = playbackController.state

    init {
        viewModelScope.launch {
            playbackController.state
                .map { it.currentTrack }
                .distinctUntilChanged()
                .collect { track ->
                    if (track != null) {
                        try {
                            libraryRepository.recordPlayed(track)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            Log.w(TAG, "Failed to record recently played track", error)
                        }
                    }
                }
        }
    }

    fun togglePlayPause() {
        viewModelScope.launch {
            playbackController.togglePlayPause()
        }
    }

    fun playAt(index: Int) {
        viewModelScope.launch {
            playbackController.playAt(index)
        }
    }

    fun playNext() {
        viewModelScope.launch {
            playbackController.playNext()
        }
    }

    fun playPrevious() {
        viewModelScope.launch {
            playbackController.playPrevious()
        }
    }

    fun toggleShuffle() {
        viewModelScope.launch {
            playbackController.toggleShuffle()
        }
    }

    fun cycleRepeatMode() {
        viewModelScope.launch {
            playbackController.cycleRepeatMode()
        }
    }

    private companion object {
        const val TAG = "PlayerViewModel"
    }
}
