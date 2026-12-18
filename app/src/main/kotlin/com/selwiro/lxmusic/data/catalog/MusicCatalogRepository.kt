package com.selwiro.lxmusic.data.catalog

import com.selwiro.lxmusic.core.source.KgMusicSource
import com.selwiro.lxmusic.core.source.KwMusicSource
import com.selwiro.lxmusic.core.source.MgMusicSource
import com.selwiro.lxmusic.core.source.MusicChart
import com.selwiro.lxmusic.core.source.MusicSource
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.SourceId
import com.selwiro.lxmusic.core.source.TxMusicSource
import com.selwiro.lxmusic.core.source.WyMusicSource
import javax.inject.Inject
import javax.inject.Singleton

interface MusicCatalogRepository {
    fun charts(source: SourceId): List<MusicChart>

    suspend fun chartSongs(
        source: SourceId,
        chartId: String,
        limit: Int = MusicSource.DEFAULT_CHART_LIMIT,
    ): List<MusicTrack>
}

@Singleton
class DefaultMusicCatalogRepository @Inject constructor(
    private val kwMusicSource: KwMusicSource,
    private val kgMusicSource: KgMusicSource,
    private val txMusicSource: TxMusicSource,
    private val wyMusicSource: WyMusicSource,
    private val mgMusicSource: MgMusicSource,
) : MusicCatalogRepository {
    override fun charts(source: SourceId): List<MusicChart> = when (source) {
        MusicSources.KW -> kwMusicSource.charts()
        MusicSources.KG -> kgMusicSource.charts()
        MusicSources.TX -> txMusicSource.charts()
        MusicSources.WY -> wyMusicSource.charts()
        MusicSources.MG -> mgMusicSource.charts()
        else -> emptyList()
    }

    override suspend fun chartSongs(
        source: SourceId,
        chartId: String,
        limit: Int,
    ): List<MusicTrack> = when (source) {
        MusicSources.KW -> kwMusicSource.chartSongs(chartId, limit)
        MusicSources.KG -> kgMusicSource.chartSongs(chartId, limit)
        MusicSources.TX -> txMusicSource.chartSongs(chartId, limit)
        MusicSources.WY -> wyMusicSource.chartSongs(chartId, limit)
        MusicSources.MG -> mgMusicSource.chartSongs(chartId, limit)
        else -> emptyList()
    }
}
