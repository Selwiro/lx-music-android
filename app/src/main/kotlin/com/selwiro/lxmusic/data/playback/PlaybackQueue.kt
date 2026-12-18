package com.selwiro.lxmusic.data.playback

import com.selwiro.lxmusic.core.source.MusicTrack

data class PlaybackQueueSnapshot(
    val tracks: List<MusicTrack> = emptyList(),
    val currentIndex: Int = -1,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val shuffleEnabled: Boolean = false,
    val shuffleOrder: List<Int> = emptyList(),
    val shufflePosition: Int = -1,
)

/**
 * Queue ordering and repeat/shuffle behavior independent of Media3.
 *
 * The queue tracks stay in their original order; shuffle maintains its own
 * permutation with the current track first so a manual jump never skips the
 * selected song.
 */
class PlaybackQueue(
    private val shuffleIndices: (List<Int>) -> List<Int> = { it.shuffled() },
) {
    var tracks: List<MusicTrack> = emptyList()
        private set

    var currentIndex: Int = -1
        private set

    var repeatMode: RepeatMode = RepeatMode.OFF
        private set

    var shuffleEnabled: Boolean = false
        private set

    private var shuffleOrder: List<Int> = emptyList()
    private var shufflePosition: Int = -1

    val currentTrack: MusicTrack?
        get() = tracks.getOrNull(currentIndex)

    fun replaceQueue(tracks: List<MusicTrack>, startIndex: Int) {
        this.tracks = tracks.toList()
        currentIndex = if (this.tracks.isEmpty()) {
            -1
        } else {
            startIndex.coerceIn(0, this.tracks.lastIndex)
        }
        rebuildShuffleOrder()
    }

    fun jumpTo(index: Int): Boolean {
        if (index !in tracks.indices) return false
        currentIndex = index
        if (shuffleEnabled) rebuildShuffleOrder()
        return true
    }

    fun append(track: MusicTrack) {
        val wasEmpty = tracks.isEmpty()
        val orderWasComplete = shuffleEnabled &&
            shuffleOrder.size == tracks.size &&
            currentIndex in shuffleOrder
        tracks = tracks + track
        if (wasEmpty) {
            currentIndex = 0
            rebuildShuffleOrder()
        } else if (shuffleEnabled) {
            if (orderWasComplete) {
                shuffleOrder = shuffleOrder + tracks.lastIndex
            } else {
                rebuildShuffleOrder()
            }
        }
    }

    fun insertNext(track: MusicTrack) {
        if (tracks.isEmpty()) {
            tracks = listOf(track)
            currentIndex = 0
            rebuildShuffleOrder()
            return
        }
        if (shuffleEnabled) {
            val orderWasComplete = shuffleOrder.size == tracks.size &&
                currentIndex in shuffleOrder
            tracks = tracks + track
            if (orderWasComplete) {
                val insertPosition = (shufflePosition + 1).coerceIn(0, shuffleOrder.size)
                shuffleOrder = shuffleOrder.toMutableList().also {
                    it.add(insertPosition, tracks.lastIndex)
                }
            } else {
                rebuildShuffleOrder()
            }
        } else {
            val insertPosition = (currentIndex.coerceAtLeast(0) + 1)
                .coerceIn(0, tracks.size)
            tracks = tracks.toMutableList().also { it.add(insertPosition, track) }
        }
    }

    fun snapshot(): PlaybackQueueSnapshot = PlaybackQueueSnapshot(
        tracks = tracks,
        currentIndex = currentIndex,
        repeatMode = repeatMode,
        shuffleEnabled = shuffleEnabled,
        shuffleOrder = shuffleOrder,
        shufflePosition = shufflePosition,
    )

    fun restore(snapshot: PlaybackQueueSnapshot) {
        tracks = snapshot.tracks.toList()
        currentIndex = if (tracks.isEmpty()) {
            -1
        } else {
            snapshot.currentIndex.coerceIn(0, tracks.lastIndex)
        }
        repeatMode = snapshot.repeatMode
        shuffleEnabled = snapshot.shuffleEnabled
        val validOrder = snapshot.shuffleOrder.filter { it in tracks.indices }
        if (shuffleEnabled && tracks.isNotEmpty() &&
            validOrder.size == tracks.size &&
            validOrder.distinct().size == validOrder.size &&
            currentIndex in validOrder
        ) {
            shuffleOrder = validOrder
            shufflePosition = snapshot.shufflePosition
                .takeIf { it in validOrder.indices && validOrder[it] == currentIndex }
                ?: validOrder.indexOf(currentIndex)
        } else {
            shuffleOrder = emptyList()
            shufflePosition = -1
            if (shuffleEnabled && tracks.isNotEmpty()) rebuildShuffleOrder()
        }
    }

    fun advance(automatic: Boolean): Int? {
        if (tracks.isEmpty()) return null
        if (automatic && repeatMode == RepeatMode.ONE) return currentIndex
        val target = if (shuffleEnabled) {
            when {
                shuffleOrder.isEmpty() -> null
                shufflePosition + 1 < shuffleOrder.size -> shuffleOrder[shufflePosition + 1]
                repeatMode == RepeatMode.ALL -> shuffleOrder.first()
                else -> null
            }
        } else {
            when {
                currentIndex + 1 < tracks.size -> currentIndex + 1
                repeatMode == RepeatMode.ALL -> 0
                else -> null
            }
        }
        target?.let(::setCurrent)
        return target
    }

    fun retreat(): Int? {
        if (tracks.isEmpty()) return null
        val target = if (shuffleEnabled) {
            when {
                shuffleOrder.isEmpty() -> null
                shufflePosition - 1 >= 0 -> shuffleOrder[shufflePosition - 1]
                repeatMode == RepeatMode.ALL -> shuffleOrder.lastOrNull()
                else -> null
            }
        } else {
            when {
                currentIndex - 1 >= 0 -> currentIndex - 1
                repeatMode == RepeatMode.ALL -> tracks.lastIndex
                else -> null
            }
        }
        target?.let(::setCurrent)
        return target
    }

    fun setRepeatMode(mode: RepeatMode) {
        repeatMode = mode
    }

    fun cycleRepeatMode(): RepeatMode {
        repeatMode = repeatMode.next()
        return repeatMode
    }

    fun toggleShuffle() {
        shuffleEnabled = !shuffleEnabled
        rebuildShuffleOrder()
    }

    private fun setCurrent(index: Int) {
        currentIndex = index
        if (shuffleEnabled) {
            shufflePosition = shuffleOrder.indexOf(index).takeIf { it >= 0 } ?: 0
        }
    }

    private fun rebuildShuffleOrder() {
        if (!shuffleEnabled || tracks.isEmpty()) {
            shuffleOrder = emptyList()
            shufflePosition = -1
            return
        }
        val current = currentIndex.takeIf { it in tracks.indices } ?: return
        val remaining = tracks.indices.filter { it != current }
        shuffleOrder = listOf(current) + shuffleIndices(remaining)
        shufflePosition = 0
    }
}
