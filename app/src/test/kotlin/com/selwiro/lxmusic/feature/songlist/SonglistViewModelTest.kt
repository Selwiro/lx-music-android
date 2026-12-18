package com.selwiro.lxmusic.feature.songlist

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
class SonglistViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var repository: FakeSonglistCatalogRepository
    private lateinit var playbackController: FakeSonglistPlaybackController
    private lateinit var viewModel: SonglistViewModel

    @Before
    fun setUp() {
        repository = FakeSonglistCatalogRepository(
            playlistsBySource = mapOf(
                MusicSources.KW to listOf(
                    MusicPlaylist("kw-hot", "热歌推荐", author = "测试用户", trackCount = 2),
                ),
                MusicSources.KG to listOf(
                    MusicPlaylist("kg-top", "酷狗推荐", author = "测试用户", trackCount = 1),
                ),
            ),
        )
        playbackController = FakeSonglistPlaybackController()
        viewModel = SonglistViewModel(repository, playbackController)
    }

    @Test
    fun loadsPlaylistsOnInit() {
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(MusicSources.KW, state.selectedSource)
        assertEquals(listOf("kw-hot"), state.playlists.map { it.id })
        assertNull(state.selectedPlaylist)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
    }

    @Test
    fun playlistListFailureShowsErrorAndRetryLoadsPlaylists() {
        repository.failure = MusicSourceException("list unavailable")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.errorMessage.orEmpty().contains("list unavailable"))
        repository.failure = null
        viewModel.retry()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.errorMessage)
        assertEquals(listOf("kw-hot"), state.playlists.map { it.id })
    }

    @Test
    fun selectingSourceLoadsItsPlaylists() {
        advanceUntilIdle()

        viewModel.onSourceSelected(MusicSources.KG)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(MusicSources.KG, state.selectedSource)
        assertEquals(listOf("kg-top"), state.playlists.map { it.id })
        assertNull(state.selectedPlaylist)
    }

    @Test
    fun selectingPlaylistLoadsSongsAndBackRestoresList() {
        advanceUntilIdle()
        val playlist = viewModel.uiState.value.playlists.single()

        viewModel.onPlaylistSelected(playlist)
        advanceUntilIdle()

        val detailState = viewModel.uiState.value
        assertEquals(playlist, detailState.selectedPlaylist)
        assertEquals(listOf("kw-hot-1", "kw-hot-2"), detailState.songs.map { it.id.value })

        viewModel.onBack()

        val listState = viewModel.uiState.value
        assertNull(listState.selectedPlaylist)
        assertTrue(listState.songs.isEmpty())
        assertEquals(listOf("kw-hot"), listState.playlists.map { it.id })
    }

    @Test
    fun playlistLoadFailureShowsErrorAndRetryLoadsSongs() {
        advanceUntilIdle()
        val playlist = viewModel.uiState.value.playlists.single()
        repository.failure = MusicSourceException("playlist unavailable")

        viewModel.onPlaylistSelected(playlist)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.errorMessage.orEmpty().contains("playlist unavailable"))
        repository.failure = null
        viewModel.retry()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.errorMessage)
        assertEquals(listOf("kw-hot-1", "kw-hot-2"), state.songs.map { it.id.value })
    }

    @Test
    fun playAllStartsTheWholePlaylistQueue() {
        advanceUntilIdle()
        viewModel.onPlaylistSelected(viewModel.uiState.value.playlists.single())
        advanceUntilIdle()

        viewModel.playAll()
        advanceUntilIdle()

        assertEquals("kw-hot-1", playbackController.played.single().id.value)
        assertEquals(
            listOf("kw-hot-1", "kw-hot-2"),
            playbackController.queues.single().map { it.id.value },
        )
    }

    private fun advanceUntilIdle() {
        mainDispatcherRule.testDispatcher.scheduler.advanceUntilIdle()
    }
}

private class FakeSonglistCatalogRepository(
    private val playlistsBySource: Map<SourceId, List<MusicPlaylist>>,
) : MusicCatalogRepository {
    var failure: Throwable? = null

    override fun charts(source: SourceId): List<MusicChart> = emptyList()

    override suspend fun chartSongs(
        source: SourceId,
        chartId: String,
        limit: Int,
    ): List<MusicTrack> = emptyList()

    override suspend fun recommendedPlaylists(
        source: SourceId,
        limit: Int,
    ): List<MusicPlaylist> {
        failure?.let { throw it }
        return playlistsBySource[source].orEmpty()
    }

    override suspend fun playlistSongs(
        source: SourceId,
        playlistId: String,
        limit: Int,
    ): List<MusicTrack> {
        failure?.let { throw it }
        val ids = when (playlistId) {
            "kw-hot" -> listOf("kw-hot-1", "kw-hot-2")
            "kg-top" -> listOf("kg-top-1")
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

    override suspend fun lyrics(track: MusicTrack): Lyrics = Lyrics.Empty
}

private class FakeSonglistPlaybackController : TrackPlaybackController {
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
