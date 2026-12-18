package com.selwiro.lxmusic.data.playback

import com.selwiro.lxmusic.core.source.AudioQuality
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.TrackId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PlaybackStateStoreTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun savesAndRestoresQueueSnapshot() = runBlocking {
        val file = File(tempFolder.newFolder(), "playback_state.json")
        val store = FilePlaybackStateStore(file)
        val snapshot = PlaybackQueueSnapshot(
            tracks = listOf(track("1"), track("2")),
            currentIndex = 1,
            repeatMode = RepeatMode.ALL,
            shuffleEnabled = true,
            shuffleOrder = listOf(1, 0),
            shufflePosition = 0,
        )

        store.save(snapshot)
        val restored = FilePlaybackStateStore(file).load()

        assertEquals(snapshot, restored)
    }

    @Test
    fun emptySnapshotRemovesPreviousState() = runBlocking {
        val file = File(tempFolder.newFolder(), "playback_state.json")
        val store = FilePlaybackStateStore(file)
        store.save(PlaybackQueueSnapshot(tracks = listOf(track("1")), currentIndex = 0))

        store.save(PlaybackQueueSnapshot())

        assertFalse(file.exists())
        assertNull(store.load())
    }

    @Test
    fun corruptedFileLoadsAsNull() = runBlocking {
        val file = File(tempFolder.newFolder(), "playback_state.json")
        file.writeText("{not-json")

        assertNull(FilePlaybackStateStore(file).load())
    }

    private fun track(id: String): MusicTrack = MusicTrack(
        id = TrackId(MusicSources.KW, id),
        name = "Song $id",
        artist = "Artist",
        albumName = "Album",
        albumId = "album-$id",
        durationMs = 180_000L,
        coverUrl = null,
        qualities = listOf(AudioQuality.STANDARD_128, AudioQuality.HIGH_320),
        extra = mapOf("hash" to "hash-$id"),
    )
}
