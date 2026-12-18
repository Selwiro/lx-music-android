package com.selwiro.lxmusic.core.source

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class KwLiveSearchTest {
    @Test
    fun searchesLiveKwEndpointWhenEnabled() = runBlocking {
        assumeTrue(
            "Set LX_LIVE_SOURCE_CHECK=1 to run the live KW network check",
            System.getenv("LX_LIVE_SOURCE_CHECK") == "1",
        )

        val page = KwMusicSource().searchMusic(query = "周杰伦", limit = 2)

        assertEquals(SourceId("kw"), page.source)
        assertTrue("Live KW search returned no songs", page.items.isNotEmpty())
        assertTrue(page.items.first().qualities.isNotEmpty())
        println(
            "Live KW search: items=${page.items.size}, total=${page.total}, " +
                "first=${page.items.first().name} - ${page.items.first().artist}",
        )
    }
}
