package com.selwiro.lxmusic.feature.lyrics

import com.selwiro.lxmusic.core.source.Lyrics
import com.selwiro.lxmusic.core.source.MusicTrack

data class LyricsUiState(
    val track: MusicTrack? = null,
    val lyrics: Lyrics = Lyrics.Empty,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)
