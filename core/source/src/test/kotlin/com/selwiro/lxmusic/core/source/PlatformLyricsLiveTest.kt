package com.selwiro.lxmusic.core.source

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class PlatformLyricsLiveTest {
    @Test
    fun loadsKwLyricsWhenEnabled() = runBlocking {
        assertLiveLyrics(KwMusicSource())
    }

    @Test
    fun loadsKgLyricsWhenEnabled() = runBlocking {
        assertLiveLyrics(KgMusicSource())
    }

    @Test
    fun loadsTxLyricsWhenEnabled() = runBlocking {
        assertLiveLyrics(TxMusicSource())
    }

    @Test
    fun loadsWyLyricsWhenEnabled() = runBlocking {
        assertLiveLyrics(WyMusicSource())
    }

    @Test
    fun loadsMgLyricsWhenEnabled() = runBlocking {
        assertLiveLyrics(MgMusicSource())
    }

    private suspend fun assertLiveLyrics(source: MusicSource) {
        assumeTrue(
            "Set LX_LIVE_SOURCE_CHECK=1 to run live lyric checks",
            System.getenv("LX_LIVE_SOURCE_CHECK") == "1",
        )
        val chart = source.charts().first()
        val track = source.chartSongs(chart.id, limit = 1).firstOrNull()
        assertTrue("Live chart ${source.id.value} returned no track", track != null)
        val lyrics = source.lyrics(track!!)
        assertTrue(
            "Live lyrics ${source.id.value}/${track.name} returned no lines",
            lyrics.lines.isNotEmpty(),
        )
        println("Live lyrics ${source.id.value}/${track.id.value}: ${lyrics.lines.first().text}")
    }
}
