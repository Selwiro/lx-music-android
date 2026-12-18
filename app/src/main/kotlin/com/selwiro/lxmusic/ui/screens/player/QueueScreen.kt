package com.selwiro.lxmusic.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.selwiro.lxmusic.R
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.data.playback.PlaybackState
import com.selwiro.lxmusic.ui.components.TrackArtwork

@Composable
fun QueueScreen(
    state: PlaybackState,
    onPlayIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val screenModifier = modifier
        .fillMaxSize()
        .navigationBarsPadding()
    if (state.queue.isEmpty()) {
        Box(
            modifier = screenModifier,
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 32.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_queue_music_24),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(42.dp),
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.queue_empty),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    } else {
        LazyColumn(
            modifier = screenModifier,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(
                items = state.queue,
                key = { index, track -> "${track.id.source.value}:${track.id.value}:$index" },
            ) { index, track ->
                QueueRow(
                    index = index,
                    track = track,
                    isCurrent = index == state.currentIndex,
                    onClick = { onPlayIndex(index) },
                )
            }
        }
    }
}

@Composable
private fun QueueRow(
    index: Int,
    track: MusicTrack,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val primaryText = if (isCurrent) colors.onPrimaryContainer else colors.onSurface
    val secondaryText = if (isCurrent) {
        colors.onPrimaryContainer.copy(alpha = 0.75f)
    } else {
        colors.onSurfaceVariant
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrent) colors.primaryContainer else colors.surfaceContainerLow,
        ),
        shape = RoundedCornerShape(22.dp),
        border = if (isCurrent) {
            null
        } else {
            BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f))
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.width(30.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isCurrent) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = stringResource(R.string.queue_current),
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text(
                        text = (index + 1).toString().padStart(2, '0'),
                        style = MaterialTheme.typography.labelMedium,
                        color = secondaryText,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            TrackArtwork(
                track = track,
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(14.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = listOf(track.artist, track.albumName)
                    .filter { it.isNotBlank() }
                    .joinToString(separator = " · ")
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isCurrent) {
                    Text(
                        text = stringResource(R.string.queue_current),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                    )
                }
            }
        }
    }
}
