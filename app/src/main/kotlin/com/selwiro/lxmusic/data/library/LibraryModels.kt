package com.selwiro.lxmusic.data.library

import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.TrackId

data class UserPlaylist(
    val id: String,
    val name: String,
    val tracks: List<MusicTrack> = emptyList(),
)

data class LibrarySnapshot(
    val favorites: List<MusicTrack> = emptyList(),
    val recent: List<MusicTrack> = emptyList(),
    val playlists: List<UserPlaylist> = emptyList(),
    val isLoaded: Boolean = false,
) {
    fun isFavorite(trackId: TrackId): Boolean = favorites.any { it.id == trackId }

    fun playlistContains(playlistId: String, trackId: TrackId): Boolean =
        playlists.firstOrNull { it.id == playlistId }?.tracks?.any { it.id == trackId } == true
}
