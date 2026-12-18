package com.selwiro.lxmusic.feature.library

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.TrackId
import com.selwiro.lxmusic.data.library.LibrarySnapshot
import com.selwiro.lxmusic.data.library.MusicLibraryRepository
import com.selwiro.lxmusic.data.playback.TrackPlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: MusicLibraryRepository,
    private val playbackController: TrackPlaybackController,
) : ViewModel() {
    val library: StateFlow<LibrarySnapshot> = repository.state

    private val _playbackError = MutableStateFlow<String?>(null)
    val playbackError: StateFlow<String?> = _playbackError.asStateFlow()

    private var playJob: Job? = null

    init {
        viewModelScope.launch {
            try {
                repository.load()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Failed to load music library", error)
            }
        }
    }

    fun toggleFavorite(track: MusicTrack) {
        launchAction { repository.toggleFavorite(track) }
    }

    fun removeFavorite(track: MusicTrack) {
        launchAction { repository.removeFavorite(track.id) }
    }

    fun addToPlaylist(playlistId: String, track: MusicTrack) {
        launchAction { repository.addTrackToPlaylist(playlistId, track) }
    }

    fun removeFromPlaylist(playlistId: String, trackId: TrackId) {
        launchAction { repository.removeTrackFromPlaylist(playlistId, trackId) }
    }

    fun createPlaylist(name: String) {
        launchAction { repository.createPlaylist(name) }
    }

    fun renamePlaylist(playlistId: String, name: String) {
        launchAction { repository.renamePlaylist(playlistId, name) }
    }

    fun deletePlaylist(playlistId: String) {
        launchAction { repository.deletePlaylist(playlistId) }
    }

    fun clearRecent() {
        launchAction { repository.clearRecent() }
    }

    fun play(track: MusicTrack, queue: List<MusicTrack>) {
        playJob?.cancel()
        _playbackError.value = null
        playJob = viewModelScope.launch {
            try {
                playbackController.play(track, queue)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _playbackError.value = error.message ?: error.javaClass.simpleName
            }
        }
    }

    fun playAll(tracks: List<MusicTrack>) {
        val first = tracks.firstOrNull() ?: return
        play(first, tracks)
    }

    private fun launchAction(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Music library action failed", error)
            }
        }
    }

    private companion object {
        const val TAG = "LibraryViewModel"
    }
}
