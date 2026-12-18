package com.selwiro.lxmusic.core.source

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class PlatformChartLiveTest {
    @Test
    fun loadsKwChartWhenEnabled() = runBlocking {
        assertLiveChart(KwMusicSource())
    }

    @Test
    fun loadsKgChartWhenEnabled() = runBlocking {
        assertLiveChart(KgMusicSource())
    }

    @Test
    fun loadsTxChartWhenEnabled() = runBlocking {
        assertLiveChart(TxMusicSource())
    }

    @Test
    fun loadsWyChartWhenEnabled() = runBlocking {
        assertLiveChart(WyMusicSource())
    }

    @Test
    fun loadsMgChartWhenEnabled() = runBlocking {
        assertLiveChart(MgMusicSource())
    }

    private suspend fun assertLiveChart(source: MusicSource) {
        assumeTrue(
            "Set LX_LIVE_SOURCE_CHECK=1 to run live chart checks",
            System.getenv("LX_LIVE_SOURCE_CHECK") == "1",
        )
        val chart = source.charts().first()
        val songs = source.chartSongs(chart.id, limit = 3)
        assertTrue("Live chart ${source.id.value}/${chart.id} returned no songs", songs.isNotEmpty())
        println("Live chart ${source.id.value}/${chart.id}: ${songs.take(2).joinToString { it.name }}")
    }
}
