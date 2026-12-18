package com.selwiro.lxmusic.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.selwiro.lxmusic.R
import com.selwiro.lxmusic.data.playback.PlaybackState

@Composable
fun MiniPlayerBar(
    state: PlaybackState,
    onTogglePlayPause: () -> Unit,
    onPlayPrevious: () -> Unit,
    onPlayNext: () -> Unit,
    onOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = state.currentTrack
    val title = track?.name ?: stringResource(R.string.mini_player_title)
    val subtitle = when {
        state.isPreparing -> stringResource(R.string.player_resolving_url)
        state.errorMessage != null -> state.errorMessage
        track != null -> listOf(track.artist, track.albumName)
            .filter { it.isNotBlank() }
            .joinToString(separator = " · ")
        else -> stringResource(R.string.mini_player_subtitle)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        tonalElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onPlayPrevious,
                enabled = track != null && state.queue.size > 1,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_skip_previous_24),
                    contentDescription = stringResource(R.string.player_previous),
                )
            }
            FilledTonalIconButton(
                onClick = onTogglePlayPause,
                enabled = track != null && !state.isPreparing,
            ) {
                if (state.isPreparing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        painter = painterResource(
                            if (state.isPlaying) R.drawable.ic_pause_24 else R.drawable.ic_play_24,
                        ),
                        contentDescription = stringResource(
                            if (state.isPlaying) R.string.player_pause else R.string.player_play,
                        ),
                    )
                }
            }
            IconButton(
                onClick = onPlayNext,
                enabled = track != null && state.queue.size > 1,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_skip_next_24),
                    contentDescription = stringResource(R.string.player_next),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        enabled = track != null,
                        onClick = onOpenPlayer,
                    ),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
