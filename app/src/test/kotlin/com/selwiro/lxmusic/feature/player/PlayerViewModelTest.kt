package com.selwiro.lxmusic.feature.player

import com.selwiro.lxmusic.core.source.AudioQuality
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.TrackId
import com.selwiro.lxmusic.data.library.LibrarySnapshot
import com.selwiro.lxmusic.data.library.MusicLibraryRepository
import com.selwiro.lxmusic.data.library.UserPlaylist
import com.selwiro.lxmusic.data.playback.PlaybackState
import com.selwiro.lxmusic.data.playback.TrackPlaybackController
import com.selwiro.lxmusic.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun recordsEachDistinctCurrentTrackAsRecentlyPlayed() {
        val playbackController = FakePlayerPlaybackController()
        val libraryRepository = RecordingLibraryRepository()
        val viewModel = PlayerViewModel(playbackController, libraryRepository)
        mainDispatcherRule.testDispatcher.scheduler.advanceUntilIdle()

        val first = track("1")
        val second = track("2")
        playbackController.emit(PlaybackState(currentTrack = first))
        mainDispatcherRule.testDispatcher.scheduler.advanceUntilIdle()
        playbackController.emit(PlaybackState(currentTrack = first, isPlaying = true))
        mainDispatcherRule.testDispatcher.scheduler.advanceUntilIdle()
        playbackController.emit(PlaybackState(currentTrack = second))
        mainDispatcherRule.testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(listOf("1", "2"), libraryRepository.recorded.map { it.id.value })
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

private class FakePlayerPlaybackController : TrackPlaybackController {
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

private class RecordingLibraryRepository : MusicLibraryRepository {
    private val _state = MutableStateFlow(LibrarySnapshot(isLoaded = true))
    override val state: StateFlow<LibrarySnapshot> = _state
    val recorded = mutableListOf<MusicTrack>()

    override suspend fun load() = Unit

    override suspend fun toggleFavorite(track: MusicTrack): Boolean = false

    override suspend fun removeFavorite(trackId: TrackId) = Unit

    override suspend fun recordPlayed(track: MusicTrack) {
        recorded += track
    }

    override suspend fun createPlaylist(name: String): UserPlaylist? = null

    override suspend fun renamePlaylist(playlistId: String, name: String): Boolean = false

    override suspend fun deletePlaylist(playlistId: String): Boolean = false

    override suspend fun addTrackToPlaylist(playlistId: String, track: MusicTrack): Boolean = false

    override suspend fun removeTrackFromPlaylist(playlistId: String, trackId: TrackId): Boolean =
        false

    override suspend fun clearRecent() = Unit
}
