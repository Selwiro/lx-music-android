package com.selwiro.lxmusic.ui.screens.leaderboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.selwiro.lxmusic.R
import com.selwiro.lxmusic.core.source.MusicChart
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.SourceId
import com.selwiro.lxmusic.feature.leaderboard.LeaderboardUiState
import com.selwiro.lxmusic.feature.leaderboard.LeaderboardViewModel
import com.selwiro.lxmusic.ui.components.MusicSourceChipRow
import com.selwiro.lxmusic.ui.components.ScreenHeader
import com.selwiro.lxmusic.ui.components.TrackArtwork
import com.selwiro.lxmusic.ui.components.formatPlaybackTime

private val LEADERBOARD_SOURCES = listOf(
    MusicSources.KW,
    MusicSources.KG,
    MusicSources.TX,
    MusicSources.WY,
    MusicSources.MG,
)

@Composable
fun LeaderboardScreen(
    modifier: Modifier = Modifier,
    viewModel: LeaderboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LeaderboardContent(
        state = state,
        onSourceSelected = viewModel::onSourceSelected,
        onChartSelected = viewModel::onChartSelected,
        onRetry = viewModel::retry,
        onPlayAll = viewModel::playAll,
        onTrackClick = viewModel::play,
        modifier = modifier,
    )
}

@Composable
private fun LeaderboardContent(
    state: LeaderboardUiState,
    onSourceSelected: (SourceId) -> Unit,
    onChartSelected: (String) -> Unit,
    onRetry: () -> Unit,
    onPlayAll: () -> Unit,
    onTrackClick: (MusicTrack) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        ScreenHeader(
            title = stringResource(R.string.nav_leaderboard),
            subtitle = stringResource(R.string.leaderboard_subtitle),
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 12.dp),
        )
        MusicSourceChipRow(
            sources = LEADERBOARD_SOURCES,
            selectedSource = state.selectedSource,
            onSourceSelected = onSourceSelected,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (state.charts.isNotEmpty()) {
            ChartChipRow(
                charts = state.charts,
                selectedChartId = state.selectedChartId,
                onChartSelected = onChartSelected,
            )
        }
        if (state.playbackError != null) {
            PlaybackErrorBanner(
                message = state.playbackError,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
            )
        }
        val chartName = state.selectedChartName
        val summary = if (chartName != null) {
            if (state.songs.isNotEmpty()) {
                stringResource(R.string.leaderboard_summary, chartName, state.songs.size)
            } else {
                chartName
            }
        } else {
            null
        }
        if (summary != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(
                    onClick = onPlayAll,
                    enabled = state.songs.isNotEmpty(),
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
        }
        when {
            state.isLoading -> ChartLoading(modifier = Modifier.weight(1f))
            state.errorMessage != null -> ChartError(
                message = state.errorMessage,
                onRetry = onRetry,
                modifier = Modifier.weight(1f),
            )
            state.songs.isEmpty() -> ChartEmpty(
                message = if (state.charts.isEmpty()) {
                    stringResource(R.string.leaderboard_no_charts)
                } else {
                    stringResource(R.string.leaderboard_empty)
                },
                modifier = Modifier.weight(1f),
            )
            else -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(
                    items = state.songs,
                    key = { index, track -> "$index:${track.id.source.value}_${track.id.value}" },
                ) { index, track ->
                    ChartTrackCard(
                        rank = index + 1,
                        track = track,
                        onClick = { onTrackClick(track) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartChipRow(
    charts: List<MusicChart>,
    selectedChartId: String?,
    onChartSelected: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        charts.forEach { chart ->
            FilterChip(
                selected = chart.id == selectedChartId,
                onClick = { onChartSelected(chart.id) },
                label = { Text(text = chart.name) },
                shape = RoundedCornerShape(18.dp),
            )
        }
    }
}

@Composable
private fun ChartTrackCard(
    rank: Int,
    track: MusicTrack,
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
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = rank.toString(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (rank <= 3) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center,
                modifier = Modifier.width(28.dp),
            )
            TrackArtwork(
                track = track,
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(14.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = listOf(track.artist, track.albumName)
                    .filter { it.isNotBlank() }
                    .joinToString(separator = " · ")
                if (subtitle.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatPlaybackTime(track.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ChartLoading(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(40.dp),
            strokeWidth = 3.dp,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.leaderboard_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ChartError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.leaderboard_error),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(14.dp))
        FilledTonalButton(
            onClick = onRetry,
            shape = RoundedCornerShape(20.dp),
        ) {
            Text(text = stringResource(R.string.search_retry))
        }
    }
}

@Composable
private fun ChartEmpty(
    message: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PlaybackErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(18.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}
