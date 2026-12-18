package com.selwiro.lxmusic.core.source

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class PlatformLiveSearchTest {
    @Test
    fun searchesLiveKgEndpointWhenEnabled() = runBlocking {
        assumeLiveCheckEnabled()
        val page = KgMusicSource().searchMusic(query = "周杰伦", limit = 2)
        assertEquals(MusicSources.KG, page.source)
        assertTrue("Live KG search returned no songs", page.items.isNotEmpty())
        println("Live KG search: ${page.items.size} items, total=${page.total}")
    }

    @Test
    fun searchesLiveMgEndpointWhenEnabled() = runBlocking {
        assumeLiveCheckEnabled()
        val page = MgMusicSource().searchMusic(query = "周杰伦", limit = 2)
        assertEquals(MusicSources.MG, page.source)
        assertTrue("Live MG search returned no songs", page.items.isNotEmpty())
        println("Live MG search: ${page.items.size} items, total=${page.total}")
    }

    @Test
    fun searchesLiveWyEndpointWhenEnabled() = runBlocking {
        assumeLiveCheckEnabled()
        val page = WyMusicSource().searchMusic(query = "周杰伦", limit = 2)
        assertEquals(MusicSources.WY, page.source)
        assertTrue("Live WY search returned no songs", page.items.isNotEmpty())
        println("Live WY search: ${page.items.size} items, total=${page.total}")
    }

    @Test
    fun searchesLiveTxEndpointWhenEnabled() = runBlocking {
        assumeLiveCheckEnabled()
        val page = TxMusicSource().searchMusic(query = "周杰伦", limit = 2)
        assertEquals(MusicSources.TX, page.source)
        assertTrue("Live TX search returned no songs", page.items.isNotEmpty())
        println("Live TX search: ${page.items.size} items, total=${page.total}")
    }

    private fun assumeLiveCheckEnabled() {
        assumeTrue(
            "Set LX_LIVE_SOURCE_CHECK=1 to run live platform search checks",
            System.getenv("LX_LIVE_SOURCE_CHECK") == "1",
        )
    }
}
