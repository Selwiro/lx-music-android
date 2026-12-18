package com.selwiro.lxmusic.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.selwiro.lxmusic.R
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.data.library.LibrarySnapshot
import com.selwiro.lxmusic.data.library.UserPlaylist
import com.selwiro.lxmusic.data.playback.PlaybackState
import com.selwiro.lxmusic.data.playback.RepeatMode
import com.selwiro.lxmusic.feature.library.LibraryViewModel
import com.selwiro.lxmusic.ui.components.TrackArtwork
import com.selwiro.lxmusic.ui.components.formatPlaybackTime
import com.selwiro.lxmusic.ui.theme.AppBackground

@Composable
fun PlayerScreen(
    state: PlaybackState,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPlayPrevious: () -> Unit,
    onPlayNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenLyrics: () -> Unit,
    modifier: Modifier = Modifier,
    wideLayout: Boolean = false,
    libraryViewModel: LibraryViewModel = hiltViewModel(),
) {
    val library by libraryViewModel.library.collectAsStateWithLifecycle()
    var showAddToPlaylist by remember { mutableStateOf(false) }
    val track = state.currentTrack
    val isFavorite = track != null && library.isFavorite(track.id)
    val hasQueue = state.queue.isNotEmpty()
    val duration = if (state.durationMs > 0L) state.durationMs else track?.durationMs ?: 0L
    val progress = if (duration > 0L) {
        (state.positionMs.toFloat() / duration).coerceIn(0f, 1f)
    } else {
        0f
    }

    AppBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
        ) {
            PlayerHeader(
                track = track,
                isFavorite = isFavorite,
                onBack = onBack,
                onToggleFavorite = { if (track != null) libraryViewModel.toggleFavorite(track) },
                onAddToPlaylist = { if (track != null) showAddToPlaylist = true },
            )
            if (wideLayout) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        val artSize = minOf(maxWidth * 0.78f, maxHeight * 0.55f, 360.dp)
                        PlayerTrackSummary(
                            track = track,
                            state = state,
                            hasQueue = hasQueue,
                            artSize = artSize,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        PlayerProgressBlock(
                            state = state,
                            duration = duration,
                            progress = progress,
                        )
                        PlayerStatusAndError(state = state)
                        Spacer(modifier = Modifier.height(16.dp))
                        PlayerControls(
                            state = state,
                            track = track,
                            hasQueue = hasQueue,
                            onTogglePlayPause = onTogglePlayPause,
                            onPlayPrevious = onPlayPrevious,
                            onPlayNext = onPlayNext,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeatMode = onCycleRepeatMode,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        PlayerActionsRow(
                            state = state,
                            hasQueue = hasQueue,
                            onOpenQueue = onOpenQueue,
                            onOpenLyrics = onOpenLyrics,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(modifier = Modifier.weight(1f))
                    BoxWithConstraints(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        val artSize = minOf(maxWidth * 0.86f, 340.dp)
                        PlayerTrackSummary(
                            track = track,
                            state = state,
                            hasQueue = hasQueue,
                            artSize = artSize,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    PlayerProgressBlock(
                        state = state,
                        duration = duration,
                        progress = progress,
                    )
                    PlayerStatusAndError(state = state)
                    Spacer(modifier = Modifier.height(16.dp))
                    PlayerControls(
                        state = state,
                        track = track,
                        hasQueue = hasQueue,
                        onTogglePlayPause = onTogglePlayPause,
                        onPlayPrevious = onPlayPrevious,
                        onPlayNext = onPlayNext,
                        onToggleShuffle = onToggleShuffle,
                        onCycleRepeatMode = onCycleRepeatMode,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PlayerActionsRow(
                        state = state,
                        hasQueue = hasQueue,
                        onOpenQueue = onOpenQueue,
                        onOpenLyrics = onOpenLyrics,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }

    if (track != null && showAddToPlaylist) {
        AddToPlaylistDialog(
            library = library,
            track = track,
            onDismiss = { showAddToPlaylist = false },
            onAdd = { playlist ->
                libraryViewModel.addToPlaylist(playlist.id, track)
                showAddToPlaylist = false
            },
        )
    }
}

@Composable
private fun PlayerHeader(
    track: MusicTrack?,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.navigate_back),
            )
        }
        Text(
            text = stringResource(R.string.player_title),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        IconButton(
            onClick = onToggleFavorite,
            enabled = track != null,
        ) {
            Icon(
                imageVector = if (isFavorite) {
                    Icons.Default.Favorite
                } else {
                    Icons.Default.FavoriteBorder
                },
                contentDescription = stringResource(
                    if (isFavorite) {
                        R.string.library_remove_favorite
                    } else {
                        R.string.library_add_favorite
                    },
                ),
                tint = if (isFavorite) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        IconButton(
            onClick = onAddToPlaylist,
            enabled = track != null,
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.library_add_to_playlist),
            )
        }
    }
}

@Composable
private fun PlayerTrackSummary(
    track: MusicTrack?,
    state: PlaybackState,
    hasQueue: Boolean,
    artSize: Dp,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TrackArtwork(
            track = track,
            modifier = Modifier.size(artSize),
            shape = RoundedCornerShape(32.dp),
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = track?.name ?: stringResource(R.string.player_no_track),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (track != null) {
            Spacer(modifier = Modifier.height(4.dp))
            val subtitle = listOf(track.artist, track.albumName)
                .filter { it.isNotBlank() }
                .joinToString(separator = " · ")
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (state.currentIndex >= 0 && hasQueue) {
                Text(
                    text = stringResource(
                        R.string.queue_position,
                        state.currentIndex + 1,
                        state.queue.size,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun PlayerProgressBlock(
    state: PlaybackState,
    duration: Long,
    progress: Float,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(6.dp)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatPlaybackTime(state.positionMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = formatPlaybackTime(duration),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PlayerStatusAndError(state: PlaybackState) {
    if (state.isPreparing) {
        Text(
            text = stringResource(R.string.player_resolving_url),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
    if (state.errorMessage != null) {
        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = stringResource(R.string.player_error),
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = state.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun PlayerControls(
    state: PlaybackState,
    track: MusicTrack?,
    hasQueue: Boolean,
    onTogglePlayPause: () -> Unit,
    onPlayPrevious: () -> Unit,
    onPlayNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit,
) {
    val repeatDescription = stringResource(
        when (state.repeatMode) {
            RepeatMode.OFF -> R.string.player_repeat_off
            RepeatMode.ALL -> R.string.player_repeat_all
            RepeatMode.ONE -> R.string.player_repeat_one
        },
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        IconButton(
            onClick = onToggleShuffle,
            enabled = hasQueue,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_shuffle_24),
                contentDescription = stringResource(R.string.player_shuffle),
                tint = if (state.shuffleEnabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        IconButton(
            onClick = onPlayPrevious,
            enabled = state.queue.size > 1,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_skip_previous_24),
                contentDescription = stringResource(R.string.player_previous),
            )
        }
        FilledIconButton(
            onClick = onTogglePlayPause,
            enabled = track != null && !state.isPreparing,
            modifier = Modifier.size(72.dp),
        ) {
            if (state.isPreparing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.5.dp,
                )
            } else {
                Icon(
                    painter = painterResource(
                        if (state.isPlaying) {
                            R.drawable.ic_pause_24
                        } else {
                            R.drawable.ic_play_24
                        },
                    ),
                    contentDescription = stringResource(
                        if (state.isPlaying) {
                            R.string.player_pause
                        } else {
                            R.string.player_play
                        },
                    ),
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        IconButton(
            onClick = onPlayNext,
            enabled = state.queue.size > 1,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_skip_next_24),
                contentDescription = stringResource(R.string.player_next),
            )
        }
        IconButton(
            onClick = onCycleRepeatMode,
            enabled = hasQueue,
        ) {
            Icon(
                painter = painterResource(
                    if (state.repeatMode == RepeatMode.ONE) {
                        R.drawable.ic_repeat_one_24
                    } else {
                        R.drawable.ic_repeat_24
                    },
                ),
                contentDescription = repeatDescription,
                tint = if (state.repeatMode == RepeatMode.OFF) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
        }
    }
}

@Composable
private fun PlayerActionsRow(
    state: PlaybackState,
    hasQueue: Boolean,
    onOpenQueue: () -> Unit,
    onOpenLyrics: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FilledTonalButton(
            onClick = onOpenQueue,
            enabled = hasQueue,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_queue_music_24),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.player_queue, state.queue.size),
                modifier = Modifier.padding(start = 6.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FilledTonalButton(
            onClick = onOpenLyrics,
            enabled = state.currentTrack != null,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.List,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.lyrics_title),
                modifier = Modifier.padding(start = 6.dp),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AddToPlaylistDialog(
    library: LibrarySnapshot,
    track: MusicTrack,
    onDismiss: () -> Unit,
    onAdd: (UserPlaylist) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.library_add_to_playlist)) },
        text = {
            when {
                !library.isLoaded -> Text(text = stringResource(R.string.library_loading))
                library.playlists.isEmpty() -> Text(
                    text = stringResource(R.string.library_no_playlists_hint),
                )
                else -> Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    library.playlists.forEach { playlist ->
                        val alreadyAdded = playlist.tracks.any { it.id == track.id }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(enabled = !alreadyAdded) { onAdd(playlist) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (alreadyAdded) {
                                    Icons.Default.Check
                                } else {
                                    Icons.Default.Add
                                },
                                contentDescription = null,
                                tint = if (alreadyAdded) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = playlist.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (alreadyAdded) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.library_close))
            }
        },
    )
}
