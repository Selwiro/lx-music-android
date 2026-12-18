package com.selwiro.lxmusic.ui.screens.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.selwiro.lxmusic.R
import com.selwiro.lxmusic.data.playback.PlaybackState
import com.selwiro.lxmusic.data.playback.RepeatMode

@Composable
fun PlayerScreen(
    state: PlaybackState,
    onTogglePlayPause: () -> Unit,
    onPlayPrevious: () -> Unit,
    onPlayNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = state.currentTrack
    val hasQueue = state.queue.isNotEmpty()
    val repeatDescription = stringResource(
        when (state.repeatMode) {
            RepeatMode.OFF -> R.string.player_repeat_off
            RepeatMode.ALL -> R.string.player_repeat_all
            RepeatMode.ONE -> R.string.player_repeat_one
        },
    )
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier.size(200.dp),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_music_note_24),
                    contentDescription = null,
                    modifier = Modifier.size(88.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = track?.name ?: stringResource(R.string.player_no_track),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (track != null) {
            Spacer(modifier = Modifier.height(6.dp))
            val subtitle = listOf(track.artist, track.albumName)
                .filter { it.isNotBlank() }
                .joinToString(separator = " · ")
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (state.currentIndex >= 0 && hasQueue) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.queue_position,
                        state.currentIndex + 1,
                        state.queue.size,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (state.isPreparing) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.player_resolving_url),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.errorMessage != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = stringResource(R.string.player_error),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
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
            FilledTonalIconButton(
                onClick = onTogglePlayPause,
                enabled = track != null && !state.isPreparing,
                modifier = Modifier.size(64.dp),
            ) {
                if (state.isPreparing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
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
                        modifier = Modifier.size(30.dp),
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
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(
            onClick = onOpenQueue,
            enabled = hasQueue,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_queue_music_24),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = stringResource(R.string.player_queue, state.queue.size))
        }
    }
}
