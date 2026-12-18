package com.selwiro.lxmusic.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.selwiro.lxmusic.R
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.SourceId

@Composable
fun MusicSourceChipRow(
    sources: List<SourceId>,
    selectedSource: SourceId,
    onSourceSelected: (SourceId) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        sources.forEach { source ->
            val selected = source == selectedSource
            FilterChip(
                selected = selected,
                onClick = { onSourceSelected(source) },
                label = { Text(text = stringResource(musicSourceLabelRes(source))) },
                leadingIcon = if (selected) {
                    {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                } else {
                    null
                },
                shape = RoundedCornerShape(18.dp),
            )
        }
    }
}

@StringRes
fun musicSourceLabelRes(source: SourceId): Int = when (source) {
    MusicSources.ALL -> R.string.source_all_name
    MusicSources.KW -> R.string.source_kw_name
    MusicSources.KG -> R.string.source_kg_name
    MusicSources.TX -> R.string.source_tx_name
    MusicSources.WY -> R.string.source_wy_name
    MusicSources.MG -> R.string.source_mg_name
    else -> R.string.source_kw_name
}
