package com.selwiro.lxmusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.selwiro.lxmusic.R
import com.selwiro.lxmusic.core.source.MusicTrack

private val ArtworkGradients = listOf(
    Brush.linearGradient(listOf(Color(0xFFFF6A88), Color(0xFF8B5CF6))),
    Brush.linearGradient(listOf(Color(0xFF22D3EE), Color(0xFF2563EB))),
    Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFEC4899))),
    Brush.linearGradient(listOf(Color(0xFF34D399), Color(0xFF0F766E))),
    Brush.linearGradient(listOf(Color(0xFFC084FC), Color(0xFFF43F5E))),
)

/**
 * A stable, procedural cover placeholder. It gives track lists a music-app
 * feel without shipping or downloading third-party artwork.
 */
@Composable
fun TrackArtwork(
    track: MusicTrack?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
) {
    val brush = track?.let { item ->
        val seed = item.id.value.hashCode()
        ArtworkGradients[(seed and Int.MAX_VALUE) % ArtworkGradients.size]
    } ?: Brush.linearGradient(
        listOf(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.surfaceVariant,
        ),
    )
    BoxWithConstraints(
        modifier = modifier
            .clip(shape)
            .background(brush)
            .drawBehind {
                drawCircle(
                    color = Color.White.copy(alpha = 0.11f),
                    radius = size.minDimension * 0.48f,
                    center = Offset(size.width * 0.86f, size.height * 0.10f),
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.09f),
                    radius = size.minDimension * 0.38f,
                    center = Offset(size.width * 0.10f, size.height * 0.92f),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        val iconSize = maxWidth * 0.42f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.12f)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_music_note_24),
                contentDescription = null,
                tint = if (track != null) {
                    Color.White.copy(alpha = 0.92f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                },
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
