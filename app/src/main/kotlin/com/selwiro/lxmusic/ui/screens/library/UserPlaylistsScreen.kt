package com.selwiro.lxmusic.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.selwiro.lxmusic.R
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.data.library.UserPlaylist
import com.selwiro.lxmusic.feature.library.LibraryViewModel

@Composable
fun UserPlaylistsScreen(
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val library by viewModel.library.collectAsStateWithLifecycle()
    val playbackError by viewModel.playbackError.collectAsStateWithLifecycle()
    var selectedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var renameTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteTargetId by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedPlaylist = selectedPlaylistId?.let { id ->
        library.playlists.firstOrNull { it.id == id }
    }
    val renameTarget = renameTargetId?.let { id ->
        library.playlists.firstOrNull { it.id == id }
    }
    val deleteTarget = deleteTargetId?.let { id ->
        library.playlists.firstOrNull { it.id == id }
    }

    if (selectedPlaylist != null) {
        UserPlaylistDetail(
            playlist = selectedPlaylist,
            isLoaded = library.isLoaded,
            playbackError = playbackError,
            onBack = { selectedPlaylistId = null },
            onRename = { renameTargetId = selectedPlaylist.id },
            onDelete = { deleteTargetId = selectedPlaylist.id },
            onPlay = { track -> viewModel.play(track, selectedPlaylist.tracks) },
            onPlayAll = { viewModel.playAll(selectedPlaylist.tracks) },
            onRemoveTrack = { track ->
                viewModel.removeFromPlaylist(selectedPlaylist.id, track.id)
            },
            modifier = modifier,
        )
    } else {
        UserPlaylistOverview(
            playlists = library.playlists,
            isLoaded = library.isLoaded,
            playbackError = playbackError,
            onNewPlaylist = { showCreateDialog = true },
            onPlaylistSelected = { selectedPlaylistId = it.id },
            modifier = modifier,
        )
    }

    if (showCreateDialog) {
        PlaylistNameDialog(
            title = stringResource(R.string.library_create_playlist),
            initialName = "",
            confirmLabel = stringResource(R.string.library_create),
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                viewModel.createPlaylist(name)
                showCreateDialog = false
            },
        )
    }
    if (renameTarget != null) {
        PlaylistNameDialog(
            title = stringResource(R.string.library_rename_playlist),
            initialName = renameTarget.name,
            confirmLabel = stringResource(R.string.library_save),
            onDismiss = { renameTargetId = null },
            onConfirm = { name ->
                viewModel.renamePlaylist(renameTarget.id, name)
                renameTargetId = null
            },
        )
    }
    if (deleteTarget != null) {
        DeletePlaylistDialog(
            playlistName = deleteTarget.name,
            onDismiss = { deleteTargetId = null },
            onConfirm = {
                viewModel.deletePlaylist(deleteTarget.id)
                if (selectedPlaylistId == deleteTarget.id) {
                    selectedPlaylistId = null
                }
                deleteTargetId = null
            },
        )
    }
}

@Composable
private fun UserPlaylistOverview(
    playlists: List<UserPlaylist>,
    isLoaded: Boolean,
    playbackError: String?,
    onNewPlaylist: () -> Unit,
    onPlaylistSelected: (UserPlaylist) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.library_playlist_count, playlists.size),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            FilledTonalButton(
                onClick = onNewPlaylist,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.library_new_playlist),
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
        if (playbackError != null) {
            LibraryPlaybackErrorBanner(
                message = playbackError,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
            )
        }
        when {
            !isLoaded -> LibraryLoading(modifier = Modifier.weight(1f))
            playlists.isEmpty() -> LibraryEmpty(
                message = stringResource(R.string.library_playlists_empty),
                modifier = Modifier.weight(1f),
            )
            else -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = playlists,
                    key = { it.id },
                ) { playlist ->
                    UserPlaylistCard(
                        playlist = playlist,
                        onClick = { onPlaylistSelected(playlist) },
                    )
                }
            }
        }
    }
}

@Composable
private fun UserPlaylistDetail(
    playlist: UserPlaylist,
    isLoaded: Boolean,
    playbackError: String?,
    onBack: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onPlay: (MusicTrack) -> Unit,
    onPlayAll: () -> Unit,
    onRemoveTrack: (MusicTrack) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.navigate_back),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.library_track_count, playlist.tracks.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onRename) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = stringResource(R.string.library_rename_playlist),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.library_delete_playlist),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            FilledTonalButton(
                onClick = onPlayAll,
                enabled = playlist.tracks.isNotEmpty(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.search_play_all),
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
        if (playbackError != null) {
            LibraryPlaybackErrorBanner(
                message = playbackError,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
            )
        }
        when {
            !isLoaded -> LibraryLoading(modifier = Modifier.weight(1f))
            playlist.tracks.isEmpty() -> LibraryEmpty(
                message = stringResource(R.string.library_playlist_tracks_empty),
                modifier = Modifier.weight(1f),
            )
            else -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(
                    items = playlist.tracks,
                    key = { index, track -> "$index:${track.id.source.value}_${track.id.value}" },
                ) { _, track ->
                    LibraryTrackCard(
                        track = track,
                        onClick = { onPlay(track) },
                        trailingIcon = Icons.Default.Delete,
                        trailingDescription = stringResource(R.string.library_remove_track),
                        onTrailingClick = { onRemoveTrack(track) },
                    )
                }
            }
        }
    }
}

@Composable
private fun UserPlaylistCard(
    playlist: UserPlaylist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.tertiaryContainer,
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_queue_music_24),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = stringResource(R.string.library_track_count, playlist.tracks.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun PlaylistNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(40) },
                label = { Text(text = stringResource(R.string.library_playlist_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank(),
            ) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.library_cancel))
            }
        },
    )
}

@Composable
private fun DeletePlaylistDialog(
    playlistName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.library_delete_playlist)) },
        text = {
            Text(text = stringResource(R.string.library_delete_playlist_message, playlistName))
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(R.string.library_delete_confirm),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.library_cancel))
            }
        },
    )
}
