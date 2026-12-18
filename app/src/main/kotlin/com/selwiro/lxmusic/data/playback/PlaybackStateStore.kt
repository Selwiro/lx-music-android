package com.selwiro.lxmusic.data.playback

import android.util.Log
import com.selwiro.lxmusic.core.source.AudioQuality
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.SourceId
import com.selwiro.lxmusic.core.source.TrackId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.util.UUID

interface PlaybackStateStore {
    suspend fun load(): PlaybackQueueSnapshot?

    suspend fun save(snapshot: PlaybackQueueSnapshot)
}

object NoOpPlaybackStateStore : PlaybackStateStore {
    override suspend fun load(): PlaybackQueueSnapshot? = null

    override suspend fun save(snapshot: PlaybackQueueSnapshot) = Unit
}

@Serializable
private data class StoredPlaybackTrack(
    val source: String,
    val id: String,
    val name: String,
    val artist: String,
    val albumName: String,
    val albumId: String? = null,
    val durationMs: Long = 0L,
    val coverUrl: String? = null,
    val qualities: List<String> = emptyList(),
    val extra: Map<String, String> = emptyMap(),
)

@Serializable
private data class PlaybackRecord(
    val tracks: List<StoredPlaybackTrack> = emptyList(),
    val currentIndex: Int = -1,
    val repeatMode: String = "OFF",
    val shuffleEnabled: Boolean = false,
    val shuffleOrder: List<Int> = emptyList(),
    val shufflePosition: Int = -1,
)

class FilePlaybackStateStore(
    private val file: File,
    private val json: Json = JSON,
) : PlaybackStateStore {
    private val mutex = Mutex()

    override suspend fun load(): PlaybackQueueSnapshot? = withContext(Dispatchers.IO) {
        mutex.withLock { readRecord() }
    }

    override suspend fun save(snapshot: PlaybackQueueSnapshot) = withContext(Dispatchers.IO) {
        mutex.withLock { writeRecord(snapshot) }
    }

    private fun readRecord(): PlaybackQueueSnapshot? {
        if (!file.isFile) return null
        val record = try {
            json.decodeFromString(PlaybackRecord.serializer(), file.readText(Charsets.UTF_8))
        } catch (error: Exception) {
            Log.w(TAG, "Failed to read playback state", error)
            return null
        }
        if (record.tracks.isEmpty()) return null
        val tracks = record.tracks.map { stored ->
            MusicTrack(
                id = TrackId(SourceId(stored.source), stored.id),
                name = stored.name,
                artist = stored.artist,
                albumName = stored.albumName,
                albumId = stored.albumId,
                durationMs = stored.durationMs,
                coverUrl = stored.coverUrl,
                qualities = stored.qualities.mapNotNull { quality ->
                    AudioQuality.entries.firstOrNull { it.id == quality }
                },
                extra = stored.extra,
            )
        }
        return PlaybackQueueSnapshot(
            tracks = tracks,
            currentIndex = record.currentIndex,
            repeatMode = runCatching { RepeatMode.valueOf(record.repeatMode) }
                .getOrDefault(RepeatMode.OFF),
            shuffleEnabled = record.shuffleEnabled,
            shuffleOrder = record.shuffleOrder,
            shufflePosition = record.shufflePosition,
        )
    }

    private fun writeRecord(snapshot: PlaybackQueueSnapshot) {
        if (snapshot.tracks.isEmpty()) {
            if (file.exists() && !file.delete()) {
                Log.w(TAG, "Failed to remove empty playback state file")
            }
            return
        }
        val record = PlaybackRecord(
            tracks = snapshot.tracks.map { track ->
                StoredPlaybackTrack(
                    source = track.id.source.value,
                    id = track.id.value,
                    name = track.name,
                    artist = track.artist,
                    albumName = track.albumName,
                    albumId = track.albumId,
                    durationMs = track.durationMs,
                    coverUrl = track.coverUrl,
                    qualities = track.qualities.map { it.id },
                    extra = track.extra,
                )
            },
            currentIndex = snapshot.currentIndex,
            repeatMode = snapshot.repeatMode.name,
            shuffleEnabled = snapshot.shuffleEnabled,
            shuffleOrder = snapshot.shuffleOrder,
            shufflePosition = snapshot.shufflePosition,
        )
        val parent = file.parentFile
        parent?.mkdirs()
        val temp = File(parent, "${file.name}.${UUID.randomUUID()}.tmp")
        try {
            temp.writeText(json.encodeToString(PlaybackRecord.serializer(), record), Charsets.UTF_8)
            if (!temp.renameTo(file)) {
                file.delete()
                if (!temp.renameTo(file)) {
                    throw IOException("Failed to replace playback state file")
                }
            }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    private companion object {
        const val TAG = "PlaybackStateStore"
        val JSON = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}
