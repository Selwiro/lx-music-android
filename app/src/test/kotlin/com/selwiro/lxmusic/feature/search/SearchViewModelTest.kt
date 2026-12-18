package com.selwiro.lxmusic.feature.search

import com.selwiro.lxmusic.core.source.AudioQuality
import com.selwiro.lxmusic.core.source.MusicSourceException
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.SearchPage
import com.selwiro.lxmusic.core.source.SourceId
import com.selwiro.lxmusic.core.source.TrackId
import com.selwiro.lxmusic.data.playback.PlaybackState
import com.selwiro.lxmusic.data.playback.TrackPlaybackController
import com.selwiro.lxmusic.data.playback.TrackPlaybackException
import com.selwiro.lxmusic.data.search.MusicSearchRepository
import com.selwiro.lxmusic.data.search.SearchHistoryRepository
import com.selwiro.lxmusic.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var repository: FakeSearchRepository
    private lateinit var playbackController: FakeTrackPlaybackController
    private lateinit var historyRepository: FakeSearchHistoryRepository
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
        playbackController = FakeTrackPlaybackController()
        historyRepository = FakeSearchHistoryRepository()
        viewModel = SearchViewModel(repository, playbackController, historyRepository)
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
        viewModel = SearchViewModel(repository, playbackController, historyRepository)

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

    @Test
    fun playDelegatesToPlaybackController() {
        val track = track("1")

        viewModel.play(track)
        advanceUntilIdle()

        assertEquals(listOf(track), playbackController.played)
        assertNull(viewModel.uiState.value.playbackError)
    }

    @Test
    fun playPassesVisibleSearchResultsAsQueue() {
        repository = FakeSearchRepository { _, _, _, _ ->
            pageOf(
                page = 1,
                total = 30,
                items = listOf(track("1"), track("2"), track("3")),
            )
        }
        viewModel = SearchViewModel(repository, playbackController, historyRepository)
        viewModel.onQueryChange("周杰伦")
        viewModel.search()
        advanceUntilIdle()

        viewModel.play(track("2"))
        advanceUntilIdle()

        assertEquals(
            listOf(track("1"), track("2"), track("3")),
            playbackController.queues.single(),
        )
    }

    @Test
    fun playAllStartsTheFirstVisibleResultWithTheWholeQueue() {
        repository = FakeSearchRepository { _, _, _, _ ->
            pageOf(
                page = 1,
                total = 30,
                items = listOf(track("1"), track("2"), track("3")),
            )
        }
        viewModel = SearchViewModel(repository, playbackController, historyRepository)
        viewModel.onQueryChange("周杰伦")
        viewModel.search()
        advanceUntilIdle()

        viewModel.playAll()
        advanceUntilIdle()

        assertEquals(track("1"), playbackController.played.single())
        assertEquals(
            listOf(track("1"), track("2"), track("3")),
            playbackController.queues.single(),
        )
    }

    @Test
    fun switchingSourceRerunsCurrentQueryAgainstTheSelectedPlatform() {
        repository = FakeSearchRepository { _, _, _, _ ->
            pageOf(page = 1, total = 10, items = listOf(track("1")))
        }
        viewModel = SearchViewModel(repository, playbackController, historyRepository)
        viewModel.onQueryChange("周杰伦")
        viewModel.search()
        advanceUntilIdle()

        viewModel.onSourceSelected(MusicSources.KG)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(MusicSources.KG, state.selectedSource)
        assertEquals("周杰伦", state.query)
        assertEquals(MusicSources.KG, repository.calls.last().source)
        assertEquals("周杰伦", repository.calls.last().query)
    }

    @Test
    fun switchingSourceWithBlankQueryDoesNotSearch() {
        viewModel.onSourceSelected(MusicSources.WY)
        advanceUntilIdle()

        assertEquals(MusicSources.WY, viewModel.uiState.value.selectedSource)
        assertTrue(repository.calls.isEmpty())
    }

    @Test
    fun selectingAllSourceRerunsTheQueryAgainstTheAggregateSource() {
        viewModel.onQueryChange("周杰伦")
        viewModel.onSourceSelected(MusicSources.ALL)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(MusicSources.ALL, state.selectedSource)
        assertEquals(MusicSources.ALL, repository.calls.last().source)
        assertEquals("周杰伦", repository.calls.last().query)
    }

    @Test
    fun editingQueryKeepsSelectedSource() {
        viewModel.onSourceSelected(MusicSources.TX)
        viewModel.onQueryChange("晴天")

        val state = viewModel.uiState.value
        assertEquals(MusicSources.TX, state.selectedSource)
        assertEquals("晴天", state.query)
        assertFalse(state.hasSearched)
    }

    @Test
    fun searchPersistsQueryAndReloadsItIntoHistory() {
        viewModel.onQueryChange("周杰伦")
        viewModel.search()
        advanceUntilIdle()

        assertEquals(listOf("周杰伦"), historyRepository.items)
        assertEquals(listOf("周杰伦"), viewModel.uiState.value.searchHistory)

        val reloaded = SearchViewModel(repository, playbackController, historyRepository)
        advanceUntilIdle()
        assertEquals(listOf("周杰伦"), reloaded.uiState.value.searchHistory)
    }

    @Test
    fun clearSearchHistoryClearsStateAndPersistentStore() {
        viewModel.onQueryChange("晴天")
        viewModel.search()
        advanceUntilIdle()

        viewModel.clearSearchHistory()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.searchHistory.isEmpty())
        assertTrue(historyRepository.items.isEmpty())
        assertEquals(1, historyRepository.clearCalls)
    }

    @Test
    fun sourceSwitchRefreshesHotSearchWords() {
        repository = FakeSearchRepository { _, _, _, _ ->
            pageOf(page = 1, total = 0, items = emptyList())
        }
        repository.hotSearchProvider = { source ->
            if (source == MusicSources.KW) listOf("酷我热词") else listOf("酷狗热词")
        }
        viewModel = SearchViewModel(repository, playbackController, historyRepository)
        advanceUntilIdle()

        assertEquals(listOf("酷我热词"), viewModel.uiState.value.hotSearchWords)

        viewModel.onSourceSelected(MusicSources.KG)
        advanceUntilIdle()

        assertEquals(listOf("酷狗热词"), viewModel.uiState.value.hotSearchWords)
        assertFalse(viewModel.uiState.value.isLoadingHotSearch)
    }

    @Test
    fun hotSearchFailureLeavesNoWordsAndStopsLoading() {
        repository.hotSearchProvider = { throw MusicSourceException("hot search failed") }
        viewModel = SearchViewModel(repository, playbackController, historyRepository)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.hotSearchWords.isEmpty())
        assertFalse(viewModel.uiState.value.isLoadingHotSearch)
    }

    @Test
    fun playFailureIsExposedToTheSearchScreen() {
        playbackController.failure = TrackPlaybackException("No active custom source")

        viewModel.play(track("1"))
        advanceUntilIdle()

        assertEquals(
            "No active custom source",
            viewModel.uiState.value.playbackError,
        )
    }

    @Test
    fun queueActionsDelegateToPlaybackController() {
        viewModel.playNext(track("2"))
        viewModel.addToQueue(track("3"))
        advanceUntilIdle()

        assertEquals(listOf("2"), playbackController.nextInQueue.map { it.id.value })
        assertEquals(listOf("3"), playbackController.appended.map { it.id.value })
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

private class FakeTrackPlaybackController : TrackPlaybackController {
    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state
    val played = mutableListOf<MusicTrack>()
    val queues = mutableListOf<List<MusicTrack>>()
    val nextInQueue = mutableListOf<MusicTrack>()
    val appended = mutableListOf<MusicTrack>()
    var failure: Throwable? = null

    override suspend fun play(track: MusicTrack, queue: List<MusicTrack>) {
        failure?.let { throw it }
        played += track
        queues += queue
        _state.value = PlaybackState(currentTrack = track)
    }

    override suspend fun playAt(index: Int) = Unit

    override suspend fun playNext() = Unit

    override suspend fun playPrevious() = Unit

    override suspend fun togglePlayPause() = Unit

    override suspend fun toggleShuffle() = Unit

    override suspend fun cycleRepeatMode() = Unit

    override suspend fun stop() = Unit

    override suspend fun playNextInQueue(track: MusicTrack) {
        failure?.let { throw it }
        nextInQueue += track
    }

    override suspend fun appendToQueue(track: MusicTrack) {
        failure?.let { throw it }
        appended += track
    }
}

private class FakeSearchRepository(
    private val handler: suspend (SourceId, String, Int, Int) -> SearchPage,
) : MusicSearchRepository {
    val calls = mutableListOf<Call>()
    var hotSearchProvider: suspend (SourceId) -> List<String> = { emptyList() }

    override suspend fun search(
        source: SourceId,
        query: String,
        page: Int,
        limit: Int,
    ): SearchPage {
        calls += Call(source, query, page, limit)
        return handler(source, query, page, limit)
    }

    override suspend fun hotSearch(source: SourceId): List<String> = hotSearchProvider(source)

    data class Call(
        val source: SourceId,
        val query: String,
        val page: Int,
        val limit: Int,
    )
}

private class FakeSearchHistoryRepository : SearchHistoryRepository {
    val items = mutableListOf<String>()
    var clearCalls = 0

    override suspend fun load(): List<String> = items.toList()

    override suspend fun add(query: String): List<String> {
        items.removeAll { it.equals(query, ignoreCase = true) }
        items.add(0, query)
        while (items.size > 10) {
            items.removeAt(items.lastIndex)
        }
        return items.toList()
    }

    override suspend fun clear() {
        clearCalls += 1
        items.clear()
    }
}
