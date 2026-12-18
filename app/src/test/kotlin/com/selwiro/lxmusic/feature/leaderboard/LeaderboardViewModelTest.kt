package com.selwiro.lxmusic.feature.leaderboard

import com.selwiro.lxmusic.core.source.AudioQuality
import com.selwiro.lxmusic.core.source.Lyrics
import com.selwiro.lxmusic.core.source.MusicChart
import com.selwiro.lxmusic.core.source.MusicPlaylist
import com.selwiro.lxmusic.core.source.MusicSourceException
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.SourceId
import com.selwiro.lxmusic.core.source.TrackId
import com.selwiro.lxmusic.data.catalog.MusicCatalogRepository
import com.selwiro.lxmusic.data.playback.PlaybackState
import com.selwiro.lxmusic.data.playback.TrackPlaybackController
import com.selwiro.lxmusic.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LeaderboardViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var repository: FakeMusicCatalogRepository
    private lateinit var playbackController: FakeLeaderboardPlaybackController
    private lateinit var viewModel: LeaderboardViewModel

    @Before
    fun setUp() {
        repository = FakeMusicCatalogRepository(
            chartsBySource = mapOf(
                MusicSources.KW to listOf(
                    MusicChart("hot", "热歌榜"),
                    MusicChart("new", "新歌榜"),
                ),
                MusicSources.KG to listOf(MusicChart("top500", "TOP500")),
            ),
        )
        playbackController = FakeLeaderboardPlaybackController()
        viewModel = LeaderboardViewModel(repository, playbackController)
    }

    @Test
    fun loadsChartsAndFirstChartSongsOnInit() {
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(MusicSources.KW, state.selectedSource)
        assertEquals(listOf("hot", "new"), state.charts.map { it.id })
        assertEquals("hot", state.selectedChartId)
        assertEquals("热歌榜", state.selectedChartName)
        assertEquals(listOf("hot-1", "hot-2"), state.songs.map { it.id.value })
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
    }

    @Test
    fun selectingChartLoadsItsSongs() {
        advanceUntilIdle()
        viewModel.onChartSelected("new")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("new", state.selectedChartId)
        assertEquals(listOf("new-1"), state.songs.map { it.id.value })
    }

    @Test
    fun selectingSourceReplacesChartsAndLoadsItsFirstChart() {
        advanceUntilIdle()

        viewModel.onSourceSelected(MusicSources.KG)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(MusicSources.KG, state.selectedSource)
        assertEquals("top500", state.selectedChartId)
        assertEquals(listOf("top500-1"), state.songs.map { it.id.value })
    }

    @Test
    fun chartFailureShowsErrorAndRetryLoadsSongs() {
        repository.failure = MusicSourceException("chart unavailable")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.errorMessage.orEmpty().contains("chart unavailable"))
        repository.failure = null
        viewModel.retry()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.errorMessage)
        assertEquals(listOf("hot-1", "hot-2"), state.songs.map { it.id.value })
    }

    @Test
    fun playAllStartsTheWholeChartQueue() {
        advanceUntilIdle()

        viewModel.playAll()
        advanceUntilIdle()

        assertEquals("hot-1", playbackController.played.single().id.value)
        assertEquals(listOf("hot-1", "hot-2"), playbackController.queues.single().map { it.id.value })
    }

    private fun advanceUntilIdle() {
        mainDispatcherRule.testDispatcher.scheduler.advanceUntilIdle()
    }
}

private class FakeMusicCatalogRepository(
    private val chartsBySource: Map<SourceId, List<MusicChart>>,
) : MusicCatalogRepository {
    var failure: Throwable? = null

    override fun charts(source: SourceId): List<MusicChart> =
        chartsBySource[source].orEmpty()

    override suspend fun chartSongs(
        source: SourceId,
        chartId: String,
        limit: Int,
    ): List<MusicTrack> {
        failure?.let { throw it }
        val ids = when {
            chartId == "hot" -> listOf("hot-1", "hot-2")
            chartId == "new" -> listOf("new-1")
            chartId == "top500" -> listOf("top500-1")
            else -> emptyList()
        }
        return ids.map { id ->
            MusicTrack(
                id = TrackId(source, id),
                name = "Song $id",
                artist = "Artist",
                albumName = "Album",
                albumId = null,
                durationMs = 180_000L,
                coverUrl = null,
                qualities = listOf(AudioQuality.STANDARD_128),
            )
        }
    }

    override suspend fun recommendedPlaylists(
        source: SourceId,
        limit: Int,
    ): List<MusicPlaylist> = emptyList()

    override suspend fun playlistSongs(
        source: SourceId,
        playlistId: String,
        limit: Int,
    ): List<MusicTrack> = emptyList()

    override suspend fun lyrics(track: MusicTrack): Lyrics = Lyrics.Empty
}

private class FakeLeaderboardPlaybackController : TrackPlaybackController {
    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state
    val played = mutableListOf<MusicTrack>()
    val queues = mutableListOf<List<MusicTrack>>()

    override suspend fun play(track: MusicTrack, queue: List<MusicTrack>) {
        played += track
        queues += queue
        _state.value = PlaybackState(currentTrack = track)
    }

    override suspend fun playAt(index: Int) = Unit

    override suspend fun playNext() = Unit

    override suspend fun playPrevious() = Unit

    override suspend fun togglePlayPause() = Unit

    override suspend fun toggleShuffle() = Unit

    override suspend fun cycleRepeatMode() = Unit

    override suspend fun stop() = Unit
}
