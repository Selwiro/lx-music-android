package com.selwiro.lxmusic.data.search

import com.selwiro.lxmusic.core.source.KwMusicSource
import com.selwiro.lxmusic.core.source.MusicSourceException
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.SearchPage
import com.selwiro.lxmusic.core.source.SourceId
import javax.inject.Inject
import javax.inject.Singleton

interface MusicSearchRepository {
    suspend fun search(
        source: SourceId,
        query: String,
        page: Int,
        limit: Int,
    ): SearchPage
}

@Singleton
class DefaultMusicSearchRepository @Inject constructor(
    private val kwMusicSource: KwMusicSource,
) : MusicSearchRepository {
    override suspend fun search(
        source: SourceId,
        query: String,
        page: Int,
        limit: Int,
    ): SearchPage = when (source) {
        MusicSources.KW -> kwMusicSource.searchMusic(query, page, limit)
        else -> throw MusicSourceException("Unsupported search source: ${source.value}")
    }
}
