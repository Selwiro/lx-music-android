package com.selwiro.lxmusic.data.library

import com.selwiro.lxmusic.core.source.AudioQuality
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.SourceId
import com.selwiro.lxmusic.core.source.TrackId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileMusicLibraryRepositoryTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var file: File
    private lateinit var repository: FileMusicLibraryRepository

    @Before
    fun setUp() {
        file = File(tempFolder.newFolder(), "music_library.json")
        repository = FileMusicLibraryRepository(file)
    }

    @Test
    fun favoriteTogglePersistsAndRestoresTrackMetadata() = runBlocking {
        repository.load()
        val track = track("1")

        assertTrue(repository.toggleFavorite(track))
        assertTrue(repository.state.value.isFavorite(track.id))

        val reopened = FileMusicLibraryRepository(file)
        reopened.load()

        val restored = reopened.state.value.favorites.single()
        assertEquals(track.id, restored.id)
        assertEquals("Song 1", restored.name)
        assertEquals("Artist", restored.artist)
        assertEquals("hash-1", restored.extra["hash"])
        assertEquals(listOf(AudioQuality.STANDARD_128, AudioQuality.HIGH_320), restored.qualities)

        assertFalse(reopened.toggleFavorite(track))
        assertTrue(reopened.state.value.favorites.isEmpty())
    }

    @Test
    fun recentDeduplicatesAndClearPersists() = runBlocking {
        repository.load()
        repository.recordPlayed(track("1"))
        repository.recordPlayed(track("2"))
        repository.recordPlayed(track("1"))

        assertEquals(listOf("1", "2"), repository.state.value.recent.map { it.id.value })

        repository.clearRecent()
        assertTrue(repository.state.value.recent.isEmpty())

        val reopened = FileMusicLibraryRepository(file)
        reopened.load()
        assertTrue(reopened.state.value.recent.isEmpty())
    }

    @Test
    fun userPlaylistsSupportLifecycleAndPersistence() = runBlocking {
        repository.load()
        val first = track("1")
        val second = track("2")

        val playlist = repository.createPlaylist("  我的  歌单  ")
        assertTrue(playlist != null)
        assertEquals("我的 歌单", playlist?.name)
        assertNull(repository.createPlaylist("   "))

        val playlistId = playlist!!.id
        assertTrue(repository.addTrackToPlaylist(playlistId, first))
        assertFalse(repository.addTrackToPlaylist(playlistId, first))
        assertTrue(repository.addTrackToPlaylist(playlistId, second))
        assertTrue(repository.renamePlaylist(playlistId, "新的名字"))

        val reopened = FileMusicLibraryRepository(file)
        reopened.load()
        val restored = reopened.state.value.playlists.single()
        assertEquals("新的名字", restored.name)
        assertEquals(listOf("1", "2"), restored.tracks.map { it.id.value })

        assertTrue(reopened.removeTrackFromPlaylist(playlistId, first.id))
        assertFalse(reopened.removeTrackFromPlaylist(playlistId, first.id))
        assertEquals(listOf("2"), reopened.state.value.playlists.single().tracks.map { it.id.value })

        assertTrue(reopened.deletePlaylist(playlistId))
        assertTrue(reopened.state.value.playlists.isEmpty())
    }

    @Test
    fun corruptedFileFallsBackToEmptyLoadedLibrary() = runBlocking {
        file.writeText("{ not valid json")

        repository.load()

        val state = repository.state.value
        assertTrue(state.isLoaded)
        assertTrue(state.favorites.isEmpty())
        assertTrue(state.recent.isEmpty())
        assertTrue(state.playlists.isEmpty())
    }

    private fun track(id: String, source: SourceId = MusicSources.KW): MusicTrack = MusicTrack(
        id = TrackId(source, id),
        name = "Song $id",
        artist = "Artist",
        albumName = "Album",
        albumId = null,
        durationMs = 180_000L,
        coverUrl = null,
        qualities = listOf(AudioQuality.STANDARD_128, AudioQuality.HIGH_320),
        extra = mapOf("hash" to "hash-$id"),
    )
}
