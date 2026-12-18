package com.selwiro.lxmusic.data.playback

import com.selwiro.lxmusic.core.script.ScriptInitInfo
import com.selwiro.lxmusic.core.script.ScriptSourceCapabilities
import com.selwiro.lxmusic.core.source.AudioQuality
import com.selwiro.lxmusic.core.source.MusicSources
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.TrackId
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackPlaybackRequestFactoryTest {
    @Test
    fun buildsLegacyMusicInfoAndPicksFirstSupportedQuality() {
        val request = TrackPlaybackRequestFactory.create(
            track = track(),
            capabilities = capabilities(
                qualities = listOf("128k", "320k", "flac24bit"),
            ),
        )

        assertEquals("kw", request.source)
        assertEquals("128k", request.quality)
        val info = request.musicInfo
        assertEquals("发如雪", info["name"]?.jsonPrimitive?.contentOrNull)
        assertEquals("周杰伦", info["singer"]?.jsonPrimitive?.contentOrNull)
        assertEquals("kw", info["source"]?.jsonPrimitive?.contentOrNull)
        assertEquals("118990", info["songmid"]?.jsonPrimitive?.contentOrNull)
        assertEquals("04:59", info["interval"]?.jsonPrimitive?.contentOrNull)
        assertEquals("十一月的萧邦", info["albumName"]?.jsonPrimitive?.contentOrNull)
        assertEquals("14466", info["albumId"]?.jsonPrimitive?.contentOrNull)
        assertEquals("", info["img"]?.jsonPrimitive?.contentOrNull)
        assertEquals(4, info["types"]?.jsonArray?.size)
        assertEquals(
            "flac24bit",
            info["types"]?.jsonArray?.get(0)?.jsonObject?.get("type")?.jsonPrimitive?.contentOrNull,
        )
        assertTrue(info["_types"]?.jsonObject?.containsKey("flac24bit") == true)
        assertTrue(info["typeUrl"]?.jsonObject?.isEmpty() == true)
    }

    @Test
    fun includesSourceSpecificExtraFieldsInLegacyMusicInfo() {
        val request = TrackPlaybackRequestFactory.create(
            track = track().copy(
                extra = mapOf(
                    "hash" to "FILE_HASH",
                    "strMediaMid" to "MEDIA_MID",
                ),
            ),
            capabilities = capabilities(qualities = listOf("128k")),
        )

        assertEquals("FILE_HASH", request.musicInfo["hash"]?.jsonPrimitive?.contentOrNull)
        assertEquals("MEDIA_MID", request.musicInfo["strMediaMid"]?.jsonPrimitive?.contentOrNull)
    }

    @Test
    fun rejectsSourceThatIsNotSupportedByScript() {
        assertThrows(TrackPlaybackException::class.java) {
            TrackPlaybackRequestFactory.create(
                track = track(),
                capabilities = ScriptInitInfo(
                    sources = mapOf(
                        "kg" to ScriptSourceCapabilities(
                            type = "music",
                            actions = listOf("musicUrl"),
                            qualities = listOf("128k"),
                        ),
                    ),
                ),
            )
        }
    }

    @Test
    fun rejectsSourceWithoutMusicUrlAction() {
        assertThrows(TrackPlaybackException::class.java) {
            TrackPlaybackRequestFactory.create(
                track = track(),
                capabilities = ScriptInitInfo(
                    sources = mapOf(
                        "kw" to ScriptSourceCapabilities(
                            type = "music",
                            actions = listOf("lyric"),
                            qualities = listOf("128k"),
                        ),
                    ),
                ),
            )
        }
    }

    @Test
    fun rejectsTrackWithoutSharedQuality() {
        assertThrows(TrackPlaybackException::class.java) {
            TrackPlaybackRequestFactory.create(
                track = track(qualities = listOf(AudioQuality.STANDARD_128)),
                capabilities = capabilities(qualities = listOf("flac")),
            )
        }
    }

    @Test
    fun usesPreferredQualityWhenSupportedAndFallsBackWhenUnavailable() {
        val preferred = TrackPlaybackRequestFactory.create(
            track = track(
                qualities = listOf(
                    AudioQuality.FLAC,
                    AudioQuality.HIGH_320,
                    AudioQuality.STANDARD_128,
                ),
            ),
            capabilities = capabilities(listOf("128k", "320k", "flac")),
            preferredQuality = AudioQuality.FLAC,
        )
        assertEquals("flac", preferred.quality)

        val fallback = TrackPlaybackRequestFactory.create(
            track = track(),
            capabilities = capabilities(listOf("128k", "320k")),
            preferredQuality = AudioQuality.FLAC_24BIT,
        )
        assertEquals("128k", fallback.quality)
    }

    private fun capabilities(qualities: List<String>): ScriptInitInfo =
        ScriptInitInfo(
            sources = mapOf(
                "kw" to ScriptSourceCapabilities(
                    type = "music",
                    actions = listOf("musicUrl"),
                    qualities = qualities,
                ),
            ),
        )

    private fun track(
        qualities: List<AudioQuality> = listOf(
            AudioQuality.FLAC_24BIT,
            AudioQuality.FLAC,
            AudioQuality.HIGH_320,
            AudioQuality.STANDARD_128,
        ),
    ): MusicTrack = MusicTrack(
        id = TrackId(MusicSources.KW, "118990"),
        name = "发如雪",
        artist = "周杰伦",
        albumName = "十一月的萧邦",
        albumId = "14466",
        durationMs = 299_000L,
        coverUrl = null,
        qualities = qualities,
    )
}
