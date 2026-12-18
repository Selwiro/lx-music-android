package com.selwiro.lxmusic.data.search

import com.selwiro.lxmusic.core.source.KwMusicSource
import com.selwiro.lxmusic.core.source.KgMusicSource
import com.selwiro.lxmusic.core.source.MgMusicSource
import com.selwiro.lxmusic.core.source.MusicSourceException
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.SearchPage
import com.selwiro.lxmusic.core.source.SourceId
import com.selwiro.lxmusic.core.source.TxMusicSource
import com.selwiro.lxmusic.core.source.WyMusicSource
import javax.inject.Inject
import javax.inject.Singleton

interface MusicSearchRepository {
    suspend fun search(
        source: SourceId,
        query: String,
        page: Int,
        limit: Int,
    ): SearchPage

    suspend fun hotSearch(source: SourceId): List<String> = emptyList()
}

@Singleton
class DefaultMusicSearchRepository @Inject constructor(
    private val kwMusicSource: KwMusicSource,
    private val kgMusicSource: KgMusicSource,
    private val txMusicSource: TxMusicSource,
    private val wyMusicSource: WyMusicSource,
    private val mgMusicSource: MgMusicSource,
) : MusicSearchRepository {
    private val searchSources = listOf(
        kwMusicSource,
        kgMusicSource,
        txMusicSource,
        wyMusicSource,
        mgMusicSource,
    )

    override suspend fun search(
        source: SourceId,
        query: String,
        page: Int,
        limit: Int,
    ): SearchPage = when (source) {
        MusicSources.ALL -> aggregateSearch(searchSources, query, page, limit)
        MusicSources.KW -> kwMusicSource.searchMusic(query, page, limit)
        MusicSources.KG -> kgMusicSource.searchMusic(query, page, limit)
        MusicSources.TX -> txMusicSource.searchMusic(query, page, limit)
        MusicSources.WY -> wyMusicSource.searchMusic(query, page, limit)
        MusicSources.MG -> mgMusicSource.searchMusic(query, page, limit)
        else -> throw MusicSourceException("Unsupported search source: ${source.value}")
    }

    override suspend fun hotSearch(source: SourceId): List<String> = when (source) {
        MusicSources.KW -> kwMusicSource.hotSearch()
        MusicSources.KG -> kgMusicSource.hotSearch()
        MusicSources.TX -> txMusicSource.hotSearch()
        MusicSources.WY -> wyMusicSource.hotSearch()
        MusicSources.MG -> mgMusicSource.hotSearch()
        else -> emptyList()
    }
}
