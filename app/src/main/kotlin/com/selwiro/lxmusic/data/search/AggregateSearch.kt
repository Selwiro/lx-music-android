package com.selwiro.lxmusic.data.search

import com.selwiro.lxmusic.core.source.MusicSource
import com.selwiro.lxmusic.core.source.MusicSourceException
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.SearchPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Queries all sources concurrently and interleaves one result from each source
 * so the first page shows every platform instead of grouping by source.
 *
 * A source failure is tolerated while another source still returns a page. If
 * every source fails, the first failure is surfaced to the caller.
 */
internal suspend fun aggregateSearch(
    sources: List<MusicSource>,
    query: String,
    page: Int,
    limit: Int,
): SearchPage = coroutineScope {
    require(sources.isNotEmpty()) { "sources must not be empty" }
    val perSourceLimit = maxOf(1, limit / sources.size)
    val outcomes = sources.map { source ->
        async {
            try {
                Result.success(source.searchMusic(query, page, perSourceLimit))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Result.failure(error)
            }
        }
    }.awaitAll()

    val pages = outcomes.mapNotNull { it.getOrNull() }
    if (pages.isEmpty()) {
        val failure = outcomes.firstNotNullOfOrNull { it.exceptionOrNull() }
        throw MusicSourceException(
            message = "All search sources failed" + failure?.message?.let { ": $it" }.orEmpty(),
            cause = failure,
        )
    }

    val sourceItems = pages.map { it.items }
    val mergedItems = buildList {
        val largestPage = sourceItems.maxOfOrNull { it.size } ?: 0
        for (index in 0 until largestPage) {
            for (items in sourceItems) {
                items.getOrNull(index)?.let(::add)
            }
        }
    }.distinctBy { it.id }

    SearchPage(
        source = MusicSources.ALL,
        items = mergedItems,
        page = page,
        limit = limit,
        total = pages.sumOf { it.total },
        hasMore = pages.any { it.hasMore },
    )
}
