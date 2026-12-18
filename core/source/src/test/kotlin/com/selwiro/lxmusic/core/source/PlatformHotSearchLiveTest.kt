package com.selwiro.lxmusic.core.source

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class PlatformHotSearchLiveTest {
    @Test
    fun kwHotSearchWhenEnabled() = runBlocking {
        assertLiveHotSearch("kw") { KwMusicSource().hotSearch() }
    }

    @Test
    fun kgHotSearchWhenEnabled() = runBlocking {
        assertLiveHotSearch("kg") { KgMusicSource().hotSearch() }
    }

    @Test
    fun txHotSearchWhenEnabled() = runBlocking {
        assertLiveHotSearch("tx") { TxMusicSource().hotSearch() }
    }

    @Test
    fun wyHotSearchWhenEnabled() = runBlocking {
        assertLiveHotSearch("wy") { WyMusicSource().hotSearch() }
    }

    @Test
    fun mgHotSearchWhenEnabled() = runBlocking {
        assertLiveHotSearch("mg") { MgMusicSource().hotSearch() }
    }

    private suspend fun assertLiveHotSearch(
        sourceName: String,
        load: suspend () -> List<String>,
    ) {
        assumeTrue(
            "Set LX_LIVE_SOURCE_CHECK=1 to run live hot-search checks",
            System.getenv("LX_LIVE_SOURCE_CHECK") == "1",
        )
        val words = load()
        assertTrue("Live $sourceName hot search returned no words", words.isNotEmpty())
        println("Live $sourceName hot search: ${words.take(3)}")
    }
}
