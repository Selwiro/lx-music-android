package com.selwiro.lxmusic.core.source

data class MusicPlaylist(
    val id: String,
    val name: String,
    val author: String = "",
    val trackCount: Int = 0,
    val coverUrl: String? = null,
)
