package com.selwiro.lxmusic.feature.leaderboard

import com.selwiro.lxmusic.core.source.MusicChart
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.SourceId

data class LeaderboardUiState(
    val selectedSource: SourceId = MusicSources.KW,
    val charts: List<MusicChart> = emptyList(),
    val selectedChartId: String? = null,
    val selectedChartName: String? = null,
    val songs: List<MusicTrack> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val playbackError: String? = null,
)
