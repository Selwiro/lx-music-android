package com.selwiro.lxmusic.data.playback

import com.selwiro.lxmusic.core.source.AudioQuality
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.SourceId
import com.selwiro.lxmusic.core.source.TrackId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PlaybackUrlCacheTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun prefersMatchingQualityThenFallsBackToSameTrack() = runBlocking {
        val file = File(tempFolder.newFolder(), "url_cache.json")
        val cache = FilePlaybackUrlCache(file, clock = { 1_000L })
        val track = track(MusicSources.KW, "1")
        cache.put(track, "128k", "url-128")
        cache.put(track, "flac", "url-flac")

        assertEquals("url-flac", cache.findFallback(track, "flac"))
        assertEquals("url-flac", cache.findFallback(track, "320k"))
        val reopened = FilePlaybackUrlCache(file, clock = { 1_000L })
        assertEquals("url-flac", reopened.findFallback(track, "flac"))
    }

    @Test
    fun fallsBackToSameSongFromAnotherSource() = runBlocking {
        val cache = FilePlaybackUrlCache(
            File(tempFolder.newFolder(), "url_cache.json"),
            clock = { 1_000L },
        )
        val kwTrack = track(MusicSources.KW, "1", name = "晴天", artist = "周杰伦")
        val wyTrack = track(MusicSources.WY, "999", name = " 晴天 ", artist = "周杰伦")
        cache.put(kwTrack, "320k", "url-wy-fallback")

        assertEquals("url-wy-fallback", cache.findFallback(wyTrack, "320k"))
    }

    @Test
    fun expiresOldEntriesAndClearRemovesCache() = runBlocking {
        var now = 1_000L
        val file = File(tempFolder.newFolder(), "url_cache.json")
        val cache = FilePlaybackUrlCache(file, clock = { now })
        val track = track(MusicSources.KW, "1")
        cache.put(track, "128k", "url-128")

        now += 25L * 60L * 60L * 1000L
        assertNull(cache.findFallback(track, "128k"))

        now = 1_000L
        cache.put(track, "128k", "url-128")
        cache.clear()
        assertNull(cache.findFallback(track, "128k"))
    }

    private fun track(
        source: SourceId,
        id: String,
        name: String = "Song $id",
        artist: String = "Artist",
    ): MusicTrack = MusicTrack(
        id = TrackId(source, id),
        name = name,
        artist = artist,
        albumName = "Album",
        albumId = null,
        durationMs = 180_000L,
        coverUrl = null,
        qualities = listOf(AudioQuality.STANDARD_128),
    )
}
