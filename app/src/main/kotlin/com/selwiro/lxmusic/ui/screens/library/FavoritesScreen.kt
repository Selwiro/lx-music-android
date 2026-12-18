package com.selwiro.lxmusic.ui.screens.library

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.selwiro.lxmusic.R
import com.selwiro.lxmusic.feature.library.LibraryViewModel

@Composable
fun FavoritesScreen(
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val library by viewModel.library.collectAsStateWithLifecycle()
    val playbackError by viewModel.playbackError.collectAsStateWithLifecycle()
    val tracks = library.favorites

    LibraryTrackList(
        tracks = tracks,
        isLoaded = library.isLoaded,
        countText = stringResource(R.string.library_track_count, tracks.size),
        emptyMessage = stringResource(R.string.library_favorites_empty),
        playbackError = playbackError,
        onPlay = { track -> viewModel.play(track, tracks) },
        onPlayAll = { viewModel.playAll(tracks) },
        trailingIcon = Icons.Default.Favorite,
        trailingDescription = stringResource(R.string.library_remove_favorite),
        onTrailingClick = viewModel::removeFavorite,
        modifier = modifier,
    )
}
