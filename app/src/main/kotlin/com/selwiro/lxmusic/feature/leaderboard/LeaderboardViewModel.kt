package com.selwiro.lxmusic.feature.leaderboard

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.selwiro.lxmusic.core.source.MusicChart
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
class LeaderboardViewModel @Inject constructor(
    private val repository: MusicCatalogRepository,
    private val playbackController: TrackPlaybackController,
) : ViewModel() {
    private val _uiState = MutableStateFlow(LeaderboardUiState())
    val uiState: StateFlow<LeaderboardUiState> = _uiState.asStateFlow()

    private var songsJob: Job? = null
    private var playJob: Job? = null

    init {
        loadSource(MusicSources.KW)
    }

    fun onSourceSelected(source: SourceId) {
        if (_uiState.value.selectedSource == source) return
        loadSource(source)
    }

    fun onChartSelected(chartId: String) {
        val current = _uiState.value
        if (current.selectedChartId == chartId && (current.isLoading || current.songs.isNotEmpty())) {
            return
        }
        val chart = current.charts.firstOrNull { it.id == chartId } ?: return
        loadChart(current.selectedSource, chart)
    }

    fun retry() {
        val current = _uiState.value
        val chart = current.charts.firstOrNull { it.id == current.selectedChartId } ?: return
        loadChart(current.selectedSource, chart)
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

    private fun loadSource(source: SourceId) {
        songsJob?.cancel()
        val charts = repository.charts(source)
        val firstChart = charts.firstOrNull()
        _uiState.update {
            it.copy(
                selectedSource = source,
                charts = charts,
                selectedChartId = firstChart?.id,
                selectedChartName = firstChart?.name,
                songs = emptyList(),
                isLoading = firstChart != null,
                errorMessage = null,
                playbackError = null,
            )
        }
        if (firstChart != null) {
            fetchSongs(source, firstChart)
        }
    }

    private fun loadChart(source: SourceId, chart: MusicChart) {
        songsJob?.cancel()
        _uiState.update {
            it.copy(
                selectedChartId = chart.id,
                selectedChartName = chart.name,
                songs = emptyList(),
                isLoading = true,
                errorMessage = null,
                playbackError = null,
            )
        }
        fetchSongs(source, chart)
    }

    private fun fetchSongs(source: SourceId, chart: MusicChart) {
        songsJob = viewModelScope.launch {
            try {
                val songs = repository.chartSongs(source, chart.id, CHART_LIMIT)
                _uiState.update { current ->
                    if (current.selectedSource != source || current.selectedChartId != chart.id) {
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
                Log.w(TAG, "Chart load failed for ${source.value}/${chart.id}", error)
                _uiState.update { current ->
                    if (current.selectedSource != source || current.selectedChartId != chart.id) {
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
        private const val TAG = "LeaderboardViewModel"
        const val CHART_LIMIT = MusicSource.DEFAULT_CHART_LIMIT
    }
}
