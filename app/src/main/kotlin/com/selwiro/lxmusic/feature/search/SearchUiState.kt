package com.selwiro.lxmusic.feature.search

import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.SourceId
import com.selwiro.lxmusic.core.source.MusicTrack

data class SearchUiState(
    val query: String = "",
    val selectedSource: SourceId = MusicSources.KW,
    val items: List<MusicTrack> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasSearched: Boolean = false,
    val errorMessage: String? = null,
    val page: Int = 0,
    val total: Int = 0,
    val hasMore: Boolean = false,
    val playbackError: String? = null,
    val searchHistory: List<String> = emptyList(),
    val hotSearchWords: List<String> = emptyList(),
    val isLoadingHotSearch: Boolean = false,
)
