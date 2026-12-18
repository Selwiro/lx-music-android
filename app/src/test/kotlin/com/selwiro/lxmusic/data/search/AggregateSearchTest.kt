package com.selwiro.lxmusic.data.search

import com.selwiro.lxmusic.core.source.AudioQuality
import com.selwiro.lxmusic.core.source.MusicSource
import com.selwiro.lxmusic.core.source.MusicSourceException
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.SearchPage
import com.selwiro.lxmusic.core.source.SourceId
import com.selwiro.lxmusic.core.source.TrackId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AggregateSearchTest {
    @Test
    fun mergesInterleavesAndCombinesTotals() = runBlocking {
        val kw = FakeSource(MusicSources.KW) { _, page, limit ->
            SearchPage(
                source = MusicSources.KW,
                items = listOf(track(MusicSources.KW, "1"), track(MusicSources.KW, "2")),
                page = page,
                limit = limit,
                total = 5,
                hasMore = true,
            )
        }
        val kg = FakeSource(MusicSources.KG) { _, page, limit ->
            SearchPage(
                source = MusicSources.KG,
                items = listOf(track(MusicSources.KG, "1")),
                page = page,
                limit = limit,
                total = 1,
                hasMore = false,
            )
        }

        val page = aggregateSearch(
            sources = listOf(kw, kg),
            query = "周杰伦",
            page = 2,
            limit = 4,
        )

        assertEquals(MusicSources.ALL, page.source)
        assertEquals(2, page.page)
        assertEquals(4, page.limit)
        assertEquals(6, page.total)
        assertTrue(page.hasMore)
        assertEquals(
            listOf(
                TrackId(MusicSources.KW, "1"),
                TrackId(MusicSources.KG, "1"),
                TrackId(MusicSources.KW, "2"),
            ),
            page.items.map { it.id },
        )
        assertEquals(2, kw.requestedPage)
        assertEquals(2, kw.requestedLimit)
        assertEquals(2, kg.requestedPage)
        assertEquals(2, kg.requestedLimit)
    }

    @Test
    fun stopsLoadingAfterEverySourceIsExhausted() = runBlocking {
        val sources = listOf(
            FakeSource(MusicSources.KW) { _, page, limit ->
                SearchPage(
                    source = MusicSources.KW,
                    items = listOf(track(MusicSources.KW, "1")),
                    page = page,
                    limit = limit,
                    total = 1,
                    hasMore = false,
                )
            },
            FakeSource(MusicSources.KG) { _, page, limit ->
                SearchPage(
                    source = MusicSources.KG,
                    items = emptyList(),
                    page = page,
                    limit = limit,
                    total = 0,
                    hasMore = false,
                )
            },
        )

        val page = aggregateSearch(sources, "no results", page = 1, limit = 4)

        assertFalse(page.hasMore)
        assertEquals(1, page.total)
        assertEquals(1, page.items.size)
    }

    @Test
    fun partialSourceFailureKeepsSuccessfulSourceResults() = runBlocking {
        val failed = FakeSource(MusicSources.TX) { _, _, _ ->
            throw MusicSourceException("TX unavailable")
        }
        val ok = FakeSource(MusicSources.WY) { _, page, limit ->
            SearchPage(
                source = MusicSources.WY,
                items = listOf(track(MusicSources.WY, "42")),
                page = page,
                limit = limit,
                total = 1,
                hasMore = false,
            )
        }

        val page = aggregateSearch(listOf(failed, ok), "周杰伦", page = 1, limit = 4)

        assertEquals(listOf(TrackId(MusicSources.WY, "42")), page.items.map { it.id })
        assertEquals(1, page.total)
        assertFalse(page.hasMore)
    }

    @Test
    fun throwsWhenEverySourceFails() {
        val sources = listOf(
            FakeSource(MusicSources.KW) { _, _, _ -> throw MusicSourceException("KW unavailable") },
            FakeSource(MusicSources.KG) { _, _, _ -> throw MusicSourceException("KG unavailable") },
        )

        assertThrows(MusicSourceException::class.java) {
            runBlocking {
                aggregateSearch(sources, "周杰伦", page = 1, limit = 4)
            }
        }
    }

    private fun track(source: SourceId, id: String): MusicTrack = MusicTrack(
        id = TrackId(source, id),
        name = "Song $id",
        artist = "Artist $id",
        albumName = "Album $id",
        albumId = null,
        durationMs = 180_000L,
        coverUrl = null,
        qualities = listOf(AudioQuality.STANDARD_128),
    )
}

private class FakeSource(
    override val id: SourceId,
    private val handler: suspend (String, Int, Int) -> SearchPage,
) : MusicSource {
    var requestedPage: Int? = null
    var requestedLimit: Int? = null

    override suspend fun searchMusic(query: String, page: Int, limit: Int): SearchPage {
        requestedPage = page
        requestedLimit = limit
        return handler(query, page, limit)
    }
}
