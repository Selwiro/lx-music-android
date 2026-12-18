package com.selwiro.lxmusic.feature.songlist

import com.selwiro.lxmusic.core.source.MusicPlaylist
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.SourceId

data class SonglistUiState(
    val selectedSource: SourceId = MusicSources.KW,
    val playlists: List<MusicPlaylist> = emptyList(),
    val selectedPlaylist: MusicPlaylist? = null,
    val songs: List<MusicTrack> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val playbackError: String? = null,
)
