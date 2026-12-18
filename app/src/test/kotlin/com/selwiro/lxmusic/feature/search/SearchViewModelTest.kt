package com.selwiro.lxmusic.feature.search

import com.selwiro.lxmusic.core.source.AudioQuality
import com.selwiro.lxmusic.core.source.MusicSourceException
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.SearchPage
import com.selwiro.lxmusic.core.source.SourceId
import com.selwiro.lxmusic.core.source.TrackId
import com.selwiro.lxmusic.data.search.MusicSearchRepository
import com.selwiro.lxmusic.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var repository: FakeSearchRepository
    private lateinit var viewModel: SearchViewModel

    @Before
    fun setUp() {
        repository = FakeSearchRepository { _, _, page, _ ->
            when (page) {
                1 -> pageOf(page = 1, total = 31, items = listOf(track("1"), track("2")))
                2 -> pageOf(page = 2, total = 31, items = listOf(track("2"), track("3")))
                else -> error("unexpected page $page")
            }
        }
        viewModel = SearchViewModel(repository)
    }

    @Test
    fun searchLoadsFirstPage() {
        viewModel.onQueryChange("周杰伦")
        viewModel.search()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf("1", "2"), state.items.map { it.id.value })
        assertTrue(state.hasSearched)
        assertTrue(state.hasMore)
        assertFalse(state.isLoading)
        assertFalse(state.isLoadingMore)
        assertEquals(1, state.page)
        assertEquals(31, state.total)
        assertEquals(
            FakeSearchRepository.Call(
                source = MusicSources.KW,
                query = "周杰伦",
                page = 1,
                limit = SearchViewModel.PAGE_SIZE,
            ),
            repository.calls.single(),
        )
    }

    @Test
    fun loadMoreAppendsAndDeduplicatesItems() {
        viewModel.onQueryChange("周杰伦")
        viewModel.search()
        advanceUntilIdle()

        viewModel.loadMore()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf("1", "2", "3"), state.items.map { it.id.value })
        assertEquals(2, state.page)
        assertFalse(state.hasMore)
        assertFalse(state.isLoadingMore)
        assertEquals(listOf(1, 2), repository.calls.map { it.page })
    }

    @Test
    fun searchFailureExposesErrorMessage() {
        repository = FakeSearchRepository { _, _, _, _ ->
            throw MusicSourceException("KW search request failed")
        }
        viewModel = SearchViewModel(repository)

        viewModel.onQueryChange("周杰伦")
        viewModel.search()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.hasSearched)
        assertFalse(state.isLoading)
        assertTrue(state.items.isEmpty())
        assertTrue(state.errorMessage.orEmpty().contains("KW search request failed"))
    }

    @Test
    fun blankQueryDoesNotCallRepository() {
        viewModel.onQueryChange("   ")
        viewModel.search()
        advanceUntilIdle()

        assertTrue(repository.calls.isEmpty())
        assertFalse(viewModel.uiState.value.hasSearched)
    }

    @Test
    fun changingQueryClearsPreviousResults() {
        viewModel.onQueryChange("周杰伦")
        viewModel.search()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.items.isNotEmpty())

        viewModel.onQueryChange("晴天")

        val state = viewModel.uiState.value
        assertEquals("晴天", state.query)
        assertTrue(state.items.isEmpty())
        assertFalse(state.hasSearched)
        assertFalse(state.isLoading)
    }

    private fun advanceUntilIdle() {
        mainDispatcherRule.testDispatcher.scheduler.advanceUntilIdle()
    }

    private fun pageOf(
        page: Int,
        total: Int,
        items: List<MusicTrack>,
    ): SearchPage = SearchPage(
        source = MusicSources.KW,
        items = items,
        page = page,
        limit = SearchViewModel.PAGE_SIZE,
        total = total,
    )

    private fun track(id: String): MusicTrack = MusicTrack(
        id = TrackId(MusicSources.KW, id),
        name = "Song $id",
        artist = "Artist $id",
        albumName = "Album $id",
        albumId = null,
        durationMs = 180_000L,
        coverUrl = null,
        qualities = listOf(AudioQuality.STANDARD_128),
    )
}

private class FakeSearchRepository(
    private val handler: suspend (SourceId, String, Int, Int) -> SearchPage,
) : MusicSearchRepository {
    val calls = mutableListOf<Call>()

    override suspend fun search(
        source: SourceId,
        query: String,
        page: Int,
        limit: Int,
    ): SearchPage {
        calls += Call(source, query, page, limit)
        return handler(source, query, page, limit)
    }

    data class Call(
        val source: SourceId,
        val query: String,
        val page: Int,
        val limit: Int,
    )
}
