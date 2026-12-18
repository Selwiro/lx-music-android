package com.selwiro.lxmusic.feature.lyrics

import com.selwiro.lxmusic.core.source.AudioQuality
import com.selwiro.lxmusic.core.source.LyricLine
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
class LyricsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var repository: FakeLyricsCatalogRepository
    private lateinit var playbackController: FakeLyricsPlaybackController
    private lateinit var viewModel: LyricsViewModel

    @Before
    fun setUp() {
        repository = FakeLyricsCatalogRepository(
            lyricsByTrack = mapOf(
                "1" to Lyrics(
                    lines = listOf(LyricLine(timeMs = 1_000L, text = "First")),
                ),
                "2" to Lyrics(
                    lines = listOf(LyricLine(timeMs = 2_000L, text = "Second")),
                ),
            ),
        )
        playbackController = FakeLyricsPlaybackController()
        viewModel = LyricsViewModel(repository, playbackController)
        advanceUntilIdle()
    }

    @Test
    fun loadsLyricsForCurrentTrackAndReloadsOnTrackChange() {
        playbackController.emit(PlaybackState(currentTrack = track("1")))
        advanceUntilIdle()

        assertEquals(listOf("First"), viewModel.uiState.value.lyrics.lines.map { it.text })
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.errorMessage)

        playbackController.emit(PlaybackState(currentTrack = track("2")))
        advanceUntilIdle()

        assertEquals("2", viewModel.uiState.value.track?.id?.value)
        assertEquals(listOf("Second"), viewModel.uiState.value.lyrics.lines.map { it.text })
    }

    @Test
    fun failureShowsErrorAndRetryReloadsLyrics() {
        repository.failure = MusicSourceException("lyrics unavailable")
        playbackController.emit(PlaybackState(currentTrack = track("1")))
        advanceUntilIdle()

        assertTrue(
            viewModel.uiState.value.errorMessage.orEmpty().contains("lyrics unavailable"),
        )
        repository.failure = null
        viewModel.retry()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.errorMessage)
        assertEquals(listOf("First"), state.lyrics.lines.map { it.text })
    }

    private fun advanceUntilIdle() {
        mainDispatcherRule.testDispatcher.scheduler.advanceUntilIdle()
    }

    private fun track(id: String): MusicTrack = MusicTrack(
        id = TrackId(MusicSources.KW, id),
        name = "Song $id",
        artist = "Artist",
        albumName = "Album",
        albumId = null,
        durationMs = 180_000L,
        coverUrl = null,
        qualities = listOf(AudioQuality.STANDARD_128),
    )
}

private class FakeLyricsCatalogRepository(
    private val lyricsByTrack: Map<String, Lyrics>,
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
    ): List<MusicPlaylist> = emptyList()

    override suspend fun playlistSongs(
        source: SourceId,
        playlistId: String,
        limit: Int,
    ): List<MusicTrack> = emptyList()

    override suspend fun lyrics(track: MusicTrack): Lyrics {
        failure?.let { throw it }
        return lyricsByTrack[track.id.value] ?: Lyrics.Empty
    }
}

private class FakeLyricsPlaybackController : TrackPlaybackController {
    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state

    fun emit(value: PlaybackState) {
        _state.value = value
    }

    override suspend fun play(track: MusicTrack, queue: List<MusicTrack>) = Unit

    override suspend fun playAt(index: Int) = Unit

    override suspend fun playNext() = Unit

    override suspend fun playPrevious() = Unit

    override suspend fun togglePlayPause() = Unit

    override suspend fun toggleShuffle() = Unit

    override suspend fun cycleRepeatMode() = Unit

    override suspend fun stop() = Unit
}
