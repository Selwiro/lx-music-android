package com.selwiro.lxmusic.feature.songlist

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.selwiro.lxmusic.core.source.MusicPlaylist
import com.selwiro.lxmusic.core.source.MusicSource
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.SourceId
import com.selwiro.lxmusic.data.catalog.MusicCatalogRepository
import com.selwiro.lxmusic.data.playback.TrackPlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SonglistViewModel @Inject constructor(
    private val repository: MusicCatalogRepository,
    private val playbackController: TrackPlaybackController,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SonglistUiState())
    val uiState: StateFlow<SonglistUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var playJob: Job? = null

    init {
        loadPlaylists(MusicSources.KW)
    }

    fun onSourceSelected(source: SourceId) {
        if (_uiState.value.selectedSource == source && _uiState.value.selectedPlaylist == null) return
        loadPlaylists(source)
    }

    fun onPlaylistSelected(playlist: MusicPlaylist) {
        val current = _uiState.value
        if (current.selectedPlaylist?.id == playlist.id && (current.isLoading || current.songs.isNotEmpty())) {
            return
        }
        loadPlaylistSongs(current.selectedSource, playlist)
    }

    fun onBack() {
        loadJob?.cancel()
        _uiState.update {
            it.copy(
                selectedPlaylist = null,
                songs = emptyList(),
                isLoading = false,
                errorMessage = null,
                playbackError = null,
            )
        }
    }

    fun retry() {
        val current = _uiState.value
        val selectedPlaylist = current.selectedPlaylist
        if (selectedPlaylist != null) {
            loadPlaylistSongs(current.selectedSource, selectedPlaylist)
        } else {
            loadPlaylists(current.selectedSource)
        }
    }

    fun play(track: MusicTrack) {
        playJob?.cancel()
        _uiState.update { it.copy(playbackError = null) }
        playJob = viewModelScope.launch {
            try {
                val queue = _uiState.value.songs.ifEmpty { listOf(track) }
                playbackController.play(track, queue)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(playbackError = error.message ?: error.javaClass.simpleName)
                }
            }
        }
    }

    fun playAll() {
        val firstTrack = _uiState.value.songs.firstOrNull() ?: return
        play(firstTrack)
    }

    private fun loadPlaylists(source: SourceId) {
        loadJob?.cancel()
        _uiState.update {
            it.copy(
                selectedSource = source,
                playlists = emptyList(),
                selectedPlaylist = null,
                songs = emptyList(),
                isLoading = true,
                errorMessage = null,
                playbackError = null,
            )
        }
        loadJob = viewModelScope.launch {
            try {
                val playlists = repository.recommendedPlaylists(source, PLAYLIST_LIMIT)
                _uiState.update { current ->
                    if (current.selectedSource != source || current.selectedPlaylist != null) {
                        current
                    } else {
                        current.copy(
                            playlists = playlists,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Playlist list load failed for ${source.value}", error)
                _uiState.update { current ->
                    if (current.selectedSource != source || current.selectedPlaylist != null) {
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

    private fun loadPlaylistSongs(source: SourceId, playlist: MusicPlaylist) {
        loadJob?.cancel()
        _uiState.update {
            it.copy(
                selectedPlaylist = playlist,
                songs = emptyList(),
                isLoading = true,
                errorMessage = null,
                playbackError = null,
            )
        }
        loadJob = viewModelScope.launch {
            try {
                val songs = repository.playlistSongs(source, playlist.id, SONG_LIMIT)
                _uiState.update { current ->
                    if (current.selectedSource != source || current.selectedPlaylist?.id != playlist.id) {
                        current
                    } else {
                        current.copy(
                            songs = songs,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Playlist songs load failed for ${source.value}/${playlist.id}", error)
                _uiState.update { current ->
                    if (current.selectedSource != source || current.selectedPlaylist?.id != playlist.id) {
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

    companion object {
        private const val TAG = "SonglistViewModel"
        const val PLAYLIST_LIMIT = MusicSource.DEFAULT_PLAYLIST_LIMIT
        const val SONG_LIMIT = MusicSource.DEFAULT_PLAYLIST_SONG_LIMIT
    }
}
