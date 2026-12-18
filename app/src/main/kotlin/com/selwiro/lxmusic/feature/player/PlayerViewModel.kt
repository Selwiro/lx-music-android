package com.selwiro.lxmusic.feature.player

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.selwiro.lxmusic.data.library.MusicLibraryRepository
import com.selwiro.lxmusic.data.playback.PlaybackState
import com.selwiro.lxmusic.data.playback.TrackPlaybackController
import com.selwiro.lxmusic.data.settings.UserSettingsRepository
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
    private val userSettingsRepository: UserSettingsRepository,
) : ViewModel() {
    val state: StateFlow<PlaybackState> = playbackController.state

    init {
        viewModelScope.launch {
            userSettingsRepository.audioQuality.collect { preference ->
                playbackController.setPreferredQuality(preference.toAudioQuality())
            }
        }
        viewModelScope.launch {
            playbackController.state
                .map { playbackState ->
                    if (playbackState.isPlaying) playbackState.currentTrack else null
                }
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
