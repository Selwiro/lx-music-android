package com.selwiro.lxmusic.feature.search

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.selwiro.lxmusic.core.source.MusicSource
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.SourceId
import com.selwiro.lxmusic.data.playback.TrackPlaybackController
import com.selwiro.lxmusic.data.search.MusicSearchRepository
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
class SearchViewModel @Inject constructor(
    private val repository: MusicSearchRepository,
    private val playbackController: TrackPlaybackController,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null
    private var playJob: Job? = null

    fun onQueryChange(query: String) {
        activeJob?.cancel()
        _uiState.value = SearchUiState(
            query = query,
            selectedSource = _uiState.value.selectedSource,
        )
    }

    fun onSourceSelected(source: SourceId) {
        val current = _uiState.value
        if (current.selectedSource == source) return
        activeJob?.cancel()
        _uiState.update {
            it.copy(
                selectedSource = source,
                items = emptyList(),
                isLoading = false,
                isLoadingMore = false,
                hasSearched = false,
                errorMessage = null,
                playbackError = null,
                page = 0,
                total = 0,
                hasMore = false,
            )
        }
        if (current.query.isNotBlank()) search()
    }

    fun search() {
        val query = _uiState.value.query.trim()
        val source = _uiState.value.selectedSource
        if (query.isEmpty()) return

        activeJob?.cancel()
        _uiState.update {
            it.copy(
                items = emptyList(),
                isLoading = true,
                isLoadingMore = false,
                hasSearched = true,
                errorMessage = null,
                playbackError = null,
                page = 0,
                total = 0,
                hasMore = false,
            )
        }
        activeJob = viewModelScope.launch {
            try {
                val result = repository.search(
                    source = source,
                    query = query,
                    page = 1,
                    limit = PAGE_SIZE,
                )
                _uiState.update { current ->
                    if (current.query.trim() != query || current.selectedSource != source) {
                        current
                    } else {
                        current.copy(
                            items = result.items.distinctBy { it.id },
                            isLoading = false,
                            errorMessage = null,
                            page = result.page,
                            total = result.total,
                            hasMore = result.hasMore,
                        )
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Search failed for query '$query'", error)
                _uiState.update { current ->
                    if (current.query.trim() != query || current.selectedSource != source) {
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

    fun loadMore() {
        val state = _uiState.value
        val query = state.query.trim()
        val source = state.selectedSource
        if (query.isEmpty() || state.isLoading || state.isLoadingMore || !state.hasMore) return

        activeJob?.cancel()
        _uiState.update { it.copy(isLoadingMore = true, errorMessage = null) }
        activeJob = viewModelScope.launch {
            try {
                val result = repository.search(
                    source = source,
                    query = query,
                    page = state.page + 1,
                    limit = PAGE_SIZE,
                )
                _uiState.update { current ->
                    if (current.query.trim() != query || current.selectedSource != source) {
                        current
                    } else {
                        current.copy(
                            items = (current.items + result.items).distinctBy { it.id },
                            isLoadingMore = false,
                            errorMessage = null,
                            page = result.page,
                            total = result.total,
                            hasMore = result.hasMore,
                        )
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Load more failed for query '$query'", error)
                _uiState.update { current ->
                    if (current.query.trim() != query || current.selectedSource != source) {
                        current
                    } else {
                        current.copy(
                            isLoadingMore = false,
                            errorMessage = error.message ?: error.javaClass.simpleName,
                        )
                    }
                }
            }
        }
    }

    fun retry() {
        if (_uiState.value.items.isEmpty()) search() else loadMore()
    }

    fun play(track: MusicTrack) {
        playJob?.cancel()
        _uiState.update { it.copy(playbackError = null) }
        playJob = viewModelScope.launch {
            try {
                val queue = _uiState.value.items.ifEmpty { listOf(track) }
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
        val firstTrack = _uiState.value.items.firstOrNull() ?: return
        play(firstTrack)
    }

    companion object {
        private const val TAG = "SearchViewModel"
        const val PAGE_SIZE = MusicSource.DEFAULT_SEARCH_LIMIT
    }
}
