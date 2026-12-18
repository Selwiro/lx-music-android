package com.selwiro.lxmusic.data.playback

import com.selwiro.lxmusic.core.source.AudioQuality
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.TrackId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackQueueTest {
    @Test
    fun replacesQueueAndSelectsRequestedStart() {
        val queue = PlaybackQueue()
        queue.setRepeatMode(RepeatMode.ALL)

        queue.replaceQueue(listOf(track("1"), track("2"), track("3")), 1)

        assertEquals(1, queue.currentIndex)
        assertEquals(track("2"), queue.currentTrack)
        assertEquals(RepeatMode.ALL, queue.repeatMode)
    }

    @Test
    fun emptyQueueHasNoCurrentTrackOrAdvance() {
        val queue = PlaybackQueue()

        queue.replaceQueue(emptyList(), 0)

        assertEquals(-1, queue.currentIndex)
        assertNull(queue.currentTrack)
        assertNull(queue.advance(true))
        assertNull(queue.retreat())
    }

    @Test
    fun autoAdvanceStopsAtEndWhenRepeatIsOff() {
        val queue = PlaybackQueue()
        queue.replaceQueue(listOf(track("1"), track("2")), 0)

        assertEquals(1, queue.advance(true))
        assertNull(queue.advance(true))
        assertEquals(1, queue.currentIndex)
    }

    @Test
    fun autoAdvanceRepeatsCurrentOnlyForRepeatOne() {
        val queue = PlaybackQueue()
        queue.replaceQueue(listOf(track("1"), track("2")), 0)
        queue.setRepeatMode(RepeatMode.ONE)

        assertEquals(0, queue.advance(true))
        assertEquals(1, queue.advance(false))
        assertEquals(1, queue.currentIndex)
    }

    @Test
    fun manualNavigationStopsAtBoundariesWhenRepeatIsOff() {
        val queue = PlaybackQueue()
        queue.replaceQueue(listOf(track("1"), track("2")), 0)

        assertNull(queue.retreat())
        assertEquals(1, queue.advance(false))
        assertNull(queue.advance(false))
    }

    @Test
    fun repeatAllWrapsAutoAndManualNavigation() {
        val queue = PlaybackQueue()
        queue.replaceQueue(listOf(track("1"), track("2"), track("3")), 2)
        queue.setRepeatMode(RepeatMode.ALL)

        assertEquals(0, queue.advance(true))
        assertEquals(2, queue.retreat())
        assertEquals(2, queue.currentIndex)
    }

    @Test
    fun shuffleVisitsEveryTrackOnceStartingWithCurrent() {
        val queue = PlaybackQueue { it.reversed() }
        queue.replaceQueue(
            listOf(track("1"), track("2"), track("3"), track("4")),
            0,
        )

        queue.toggleShuffle()
        val visited = mutableListOf(queue.currentIndex)
        while (true) {
            val next = queue.advance(true) ?: break
            visited += next
        }

        assertEquals(listOf(0, 3, 2, 1), visited)
    }

    @Test
    fun shuffleUsesItsOwnOrderAndReoffRestoresOriginalOrder() {
        val queue = PlaybackQueue { it.reversed() }
        queue.replaceQueue(listOf(track("1"), track("2"), track("3")), 0)
        queue.toggleShuffle()

        assertEquals(2, queue.advance(true))
        queue.toggleShuffle()
        assertNull(queue.advance(true))
        assertEquals(1, queue.retreat())
    }

    @Test
    fun appendKeepsCurrentTrackAndAddsToEnd() {
        val queue = PlaybackQueue()
        queue.replaceQueue(listOf(track("1"), track("2")), 0)

        queue.append(track("3"))

        assertEquals(listOf("1", "2", "3"), queue.tracks.map { it.id.value })
        assertEquals(0, queue.currentIndex)
        assertEquals(1, queue.advance(true))
        assertEquals(2, queue.advance(true))
    }

    @Test
    fun insertNextPlacesTrackImmediatelyAfterCurrentEvenWhenShuffled() {
        val queue = PlaybackQueue { it.reversed() }
        queue.replaceQueue(listOf(track("1"), track("2"), track("3")), 0)
        queue.toggleShuffle()

        queue.insertNext(track("4"))

        assertEquals(listOf("1", "2", "3", "4"), queue.tracks.map { it.id.value })
        assertEquals(0, queue.currentIndex)
        assertEquals(3, queue.advance(true))
        assertEquals("4", queue.currentTrack?.id?.value)
    }

    @Test
    fun snapshotRestoresQueueModesAndShuffleOrder() {
        val queue = PlaybackQueue { it.reversed() }
        queue.replaceQueue(listOf(track("1"), track("2"), track("3")), 1)
        queue.setRepeatMode(RepeatMode.ALL)
        queue.toggleShuffle()
        val snapshot = queue.snapshot()

        val restored = PlaybackQueue { error("snapshot restore must not reshuffle") }
        restored.restore(snapshot)

        assertEquals(snapshot, restored.snapshot())
        assertEquals(2, restored.advance(true))
        assertEquals(0, restored.advance(true))
        assertEquals(1, restored.advance(true))
    }

    @Test
    fun addingToEmptyQueueSelectsTheNewTrack() {
        val appendQueue = PlaybackQueue()
        appendQueue.append(track("1"))
        assertEquals(0, appendQueue.currentIndex)
        assertEquals("1", appendQueue.currentTrack?.id?.value)

        val nextQueue = PlaybackQueue()
        nextQueue.insertNext(track("2"))
        assertEquals(0, nextQueue.currentIndex)
        assertEquals("2", nextQueue.currentTrack?.id?.value)
    }

    private fun track(id: String): MusicTrack = MusicTrack(
        id = TrackId(MusicSources.KW, id),
        name = "Track $id",
        artist = "Artist",
        albumName = "Album",
        albumId = null,
        durationMs = 60_000L,
        coverUrl = null,
        qualities = listOf(AudioQuality.STANDARD_128),
    )
}
