package com.selwiro.lxmusic.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.selwiro.lxmusic.data.playback.PlaybackState
import com.selwiro.lxmusic.data.playback.TrackPlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playbackController: TrackPlaybackController,
) : ViewModel() {
    val state: StateFlow<PlaybackState> = playbackController.state

    fun togglePlayPause() {
        viewModelScope.launch {
            playbackController.togglePlayPause()
        }
    }
}
