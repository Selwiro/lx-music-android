package com.selwiro.lxmusic.data.playback

import com.selwiro.lxmusic.core.script.ScriptInitInfo
import com.selwiro.lxmusic.core.source.AudioQuality
import com.selwiro.lxmusic.core.source.MusicTrack
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.Locale

data class PlaybackRequest(
    val source: String,
    val quality: String,
    val musicInfo: JsonObject,
)

object TrackPlaybackRequestFactory {
    private const val ACTION_MUSIC_URL = "musicUrl"

    fun create(
        track: MusicTrack,
        capabilities: ScriptInitInfo,
        preferredQuality: AudioQuality? = null,
    ): PlaybackRequest {
        val sourceId = track.id.source.value
        val sourceCapabilities = capabilities.sources[sourceId]
            ?: throw TrackPlaybackException("The active custom source does not support '$sourceId'")
        if (ACTION_MUSIC_URL !in sourceCapabilities.actions) {
            throw TrackPlaybackException("The active custom source does not support musicUrl for '$sourceId'")
        }

        val availableQualities = track.qualities.map { it.id }.toSet()
        val preferredId = preferredQuality?.id
        val quality = preferredId
            ?.takeIf { it in sourceCapabilities.qualities && it in availableQualities }
            ?: sourceCapabilities.qualities.firstOrNull { it in availableQualities }
            ?: throw TrackPlaybackException("No shared quality is available for this track")

        return PlaybackRequest(
            source = sourceId,
            quality = quality,
            musicInfo = buildLegacyMusicInfo(track),
        )
    }

    private fun buildLegacyMusicInfo(track: MusicTrack): JsonObject {
        val interval = formatInterval(track.durationMs)
        val qualities = track.qualities
        val types: JsonArray = buildJsonArray {
            qualities.forEach { quality ->
                add(
                    buildJsonObject {
                        put("type", quality.id)
                        put("size", JsonNull)
                    },
                )
            }
        }
        val qualityMap = buildJsonObject {
            qualities.forEach { quality ->
                put(
                    quality.id,
                    buildJsonObject {
                        put("size", JsonNull)
                    },
                )
            }
        }
        return buildJsonObject {
            put("name", track.name)
            put("singer", track.artist)
            put("source", track.id.source.value)
            put("songmid", track.id.value)
            put("interval", interval)
            put("albumName", track.albumName)
            put("albumId", track.albumId?.let(::JsonPrimitive) ?: JsonNull)
            put("img", track.coverUrl?.let(::JsonPrimitive) ?: JsonPrimitive(""))
            put("types", types)
            put("_types", qualityMap)
            put("typeUrl", buildJsonObject {})
            track.extra.forEach { (key, value) ->
                put(key, JsonPrimitive(value))
            }
        }
    }

    private fun formatInterval(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        if (totalSeconds == 0L) return "--/--"
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}
