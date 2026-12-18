package com.selwiro.lxmusic.core.source

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class PlatformPlaylistLiveTest {
    @Test
    fun loadsKwPlaylistWhenEnabled() = runBlocking {
        assertLivePlaylist(KwMusicSource())
    }

    @Test
    fun loadsKgPlaylistWhenEnabled() = runBlocking {
        assertLivePlaylist(KgMusicSource())
    }

    @Test
    fun loadsTxPlaylistWhenEnabled() = runBlocking {
        assertLivePlaylist(TxMusicSource())
    }

    @Test
    fun loadsWyPlaylistWhenEnabled() = runBlocking {
        assertLivePlaylist(WyMusicSource())
    }

    @Test
    fun loadsMgPlaylistWhenEnabled() = runBlocking {
        assertLivePlaylist(MgMusicSource())
    }

    private suspend fun assertLivePlaylist(source: MusicSource) {
        assumeTrue(
            "Set LX_LIVE_SOURCE_CHECK=1 to run live playlist checks",
            System.getenv("LX_LIVE_SOURCE_CHECK") == "1",
        )
        val playlist = source.recommendedPlaylists(limit = 2).firstOrNull()
        assertTrue("Live playlist list ${source.id.value} is empty", playlist != null)
        val songs = source.playlistSongs(playlist!!.id, limit = 2)
        assertTrue(
            "Live playlist ${source.id.value}/${playlist.id} returned no songs",
            songs.isNotEmpty(),
        )
        println("Live playlist ${source.id.value}/${playlist.id}: ${playlist.name} -> ${songs.take(2).joinToString { it.name }}")
    }
}
