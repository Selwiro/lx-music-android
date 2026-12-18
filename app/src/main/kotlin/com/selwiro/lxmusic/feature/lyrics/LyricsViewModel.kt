package com.selwiro.lxmusic.feature.lyrics

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.data.catalog.MusicCatalogRepository
import com.selwiro.lxmusic.data.playback.PlaybackState
import com.selwiro.lxmusic.data.playback.TrackPlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LyricsViewModel @Inject constructor(
    private val repository: MusicCatalogRepository,
    private val playbackController: TrackPlaybackController,
) : ViewModel() {
    val playbackState: StateFlow<PlaybackState> = playbackController.state

    private val _uiState = MutableStateFlow(LyricsUiState())
    val uiState: StateFlow<LyricsUiState> = _uiState.asStateFlow()

    private var currentTrack: MusicTrack? = null
    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            playbackController.state
                .map { it.currentTrack }
                .distinctUntilChanged()
                .collect { track ->
                    currentTrack = track
                    if (track == null) {
                        loadJob?.cancel()
                        _uiState.value = LyricsUiState()
                    } else {
                        loadLyrics(track)
                    }
                }
        }
    }

    fun retry() {
        currentTrack?.let(::loadLyrics)
    }

    private fun loadLyrics(track: MusicTrack) {
        loadJob?.cancel()
        _uiState.value = LyricsUiState(track = track, isLoading = true)
        loadJob = viewModelScope.launch {
            try {
                val lyrics = repository.lyrics(track)
                _uiState.update { current ->
                    if (current.track?.id != track.id) {
                        current
                    } else {
                        current.copy(
                            lyrics = lyrics,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Lyrics load failed for ${track.id.source.value}/${track.id.value}", error)
                _uiState.update { current ->
                    if (current.track?.id != track.id) {
                        current
                    } else {
                        current.copy(
                            isLoading = false,
                            errorMessage = error.message ?: error.javaClass.simpleName,
                        )
                    }
                }
            }
        }
    }

    private companion object {
        const val TAG = "LyricsViewModel"
    }
}
