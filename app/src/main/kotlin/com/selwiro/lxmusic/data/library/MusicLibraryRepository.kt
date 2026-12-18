package com.selwiro.lxmusic.data.library

import android.util.Log
import com.selwiro.lxmusic.core.source.AudioQuality
import com.selwiro.lxmusic.core.source.MusicTrack
import com.selwiro.lxmusic.core.source.SourceId
import com.selwiro.lxmusic.core.source.TrackId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.util.UUID

interface MusicLibraryRepository {
    val state: StateFlow<LibrarySnapshot>

    suspend fun load()

    suspend fun toggleFavorite(track: MusicTrack): Boolean

    suspend fun removeFavorite(trackId: TrackId)

    suspend fun recordPlayed(track: MusicTrack)

    suspend fun createPlaylist(name: String): UserPlaylist?

    suspend fun renamePlaylist(playlistId: String, name: String): Boolean

    suspend fun deletePlaylist(playlistId: String): Boolean

    suspend fun addTrackToPlaylist(playlistId: String, track: MusicTrack): Boolean

    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: TrackId): Boolean

    suspend fun clearRecent()
}

@Serializable
private data class StoredTrack(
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
private data class StoredPlaylist(
    val id: String,
    val name: String,
    val trackKeys: List<String> = emptyList(),
)

@Serializable
private data class LibraryRecord(
    val version: Int = 1,
    val tracks: Map<String, StoredTrack> = emptyMap(),
    val favoriteKeys: List<String> = emptyList(),
    val recentKeys: List<String> = emptyList(),
    val playlists: List<StoredPlaylist> = emptyList(),
)

/**
 * JSON-file backed library store. It keeps the repository independent from
 * playback and UI layers, and writes atomically so preferences survive app
 * restarts without a database dependency.
 */
class FileMusicLibraryRepository(
    private val file: File,
    private val json: Json = JSON,
) : MusicLibraryRepository {
    private val _state = MutableStateFlow(LibrarySnapshot())
    override val state: StateFlow<LibrarySnapshot> = _state.asStateFlow()

    private val mutex = Mutex()
    private var record: LibraryRecord? = null

    override suspend fun load() {
        withContext(Dispatchers.IO) {
            mutex.withLock { loadLocked() }
        }
    }

    override suspend fun toggleFavorite(track: MusicTrack): Boolean = update { current ->
        val key = track.libraryKey()
        if (key in current.favoriteKeys) {
            current.copy(favoriteKeys = current.favoriteKeys - key)
                .pruned() to false
        } else {
            current.copy(
                tracks = current.tracks + (key to track.toStored()),
                favoriteKeys = listOf(key) + current.favoriteKeys.filterNot { it == key },
            ) to true
        }
    }

    override suspend fun removeFavorite(trackId: TrackId) = update { current ->
        current.copy(favoriteKeys = current.favoriteKeys - trackId.libraryKey())
            .pruned() to Unit
    }

    override suspend fun recordPlayed(track: MusicTrack) = update { current ->
        val key = track.libraryKey()
        current.copy(
            tracks = current.tracks + (key to track.toStored()),
            recentKeys = (listOf(key) + current.recentKeys.filterNot { it == key })
                .take(RECENT_LIMIT),
        ) to Unit
    }

    override suspend fun createPlaylist(name: String): UserPlaylist? {
        val sanitized = sanitizePlaylistName(name) ?: return null
        return update { current ->
            val playlistId = "user_playlist_${UUID.randomUUID()}"
            val stored = StoredPlaylist(id = playlistId, name = sanitized)
            current.copy(playlists = listOf(stored) + current.playlists) to
                UserPlaylist(id = stored.id, name = stored.name)
        }
    }

    override suspend fun renamePlaylist(playlistId: String, name: String): Boolean {
        val sanitized = sanitizePlaylistName(name) ?: return false
        return update { current ->
            if (current.playlists.none { it.id == playlistId }) {
                return@update current to false
            }
            current.copy(
                playlists = current.playlists.map {
                    if (it.id == playlistId) it.copy(name = sanitized) else it
                },
            ) to true
        }
    }

    override suspend fun deletePlaylist(playlistId: String): Boolean = update { current ->
        if (current.playlists.none { it.id == playlistId }) {
            current to false
        } else {
            current.copy(playlists = current.playlists.filterNot { it.id == playlistId })
                .pruned() to true
        }
    }

    override suspend fun addTrackToPlaylist(
        playlistId: String,
        track: MusicTrack,
    ): Boolean = update { current ->
        val playlist = current.playlists.firstOrNull { it.id == playlistId }
            ?: return@update current to false
        val key = track.libraryKey()
        if (key in playlist.trackKeys) {
            return@update current to false
        }
        current.copy(
            tracks = current.tracks + (key to track.toStored()),
            playlists = current.playlists.map {
                if (it.id == playlistId) {
                    it.copy(trackKeys = it.trackKeys + key)
                } else {
                    it
                }
            },
        ) to true
    }

    override suspend fun removeTrackFromPlaylist(
        playlistId: String,
        trackId: TrackId,
    ): Boolean = update { current ->
        val playlist = current.playlists.firstOrNull { it.id == playlistId }
            ?: return@update current to false
        val key = trackId.libraryKey()
        if (key !in playlist.trackKeys) {
            return@update current to false
        }
        current.copy(
            playlists = current.playlists.map {
                if (it.id == playlistId) {
                    it.copy(trackKeys = it.trackKeys - key)
                } else {
                    it
                }
            },
        ).pruned() to true
    }

    override suspend fun clearRecent() = update { current ->
        current.copy(recentKeys = emptyList()).pruned() to Unit
    }

    private suspend fun <T> update(block: (LibraryRecord) -> Pair<LibraryRecord, T>): T =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val current = loadLocked()
                val (next, result) = block(current)
                if (next != current) {
                    writeRecord(next)
                    record = next
                    _state.value = next.toSnapshot()
                }
                result
            }
        }

    private fun loadLocked(): LibraryRecord {
        record?.let { return it }
        val loaded = readRecord()
        record = loaded
        _state.value = loaded.toSnapshot()
        return loaded
    }

    private fun readRecord(): LibraryRecord {
        if (!file.isFile) return LibraryRecord()
        return try {
            json.decodeFromString(LibraryRecord.serializer(), file.readText(Charsets.UTF_8))
        } catch (error: Exception) {
            Log.w(TAG, "Failed to read music library; starting with an empty library", error)
            LibraryRecord()
        }
    }

    private fun writeRecord(record: LibraryRecord) {
        val parent = file.parentFile
        parent?.mkdirs()
        val temp = File(parent, "${file.name}.${UUID.randomUUID()}.tmp")
        try {
            temp.writeText(json.encodeToString(LibraryRecord.serializer(), record), Charsets.UTF_8)
            if (!temp.renameTo(file)) {
                file.delete()
                if (!temp.renameTo(file)) {
                    throw IOException("Failed to replace music library file")
                }
            }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    private fun LibraryRecord.toSnapshot(): LibrarySnapshot =
        LibrarySnapshot(
            favorites = favoriteKeys.mapNotNull { key -> tracks[key]?.toMusicTrack() },
            recent = recentKeys.mapNotNull { key -> tracks[key]?.toMusicTrack() },
            playlists = playlists.map { playlist ->
                UserPlaylist(
                    id = playlist.id,
                    name = playlist.name,
                    tracks = playlist.trackKeys.mapNotNull { key -> tracks[key]?.toMusicTrack() },
                )
            },
            isLoaded = true,
        )

    private fun LibraryRecord.pruned(): LibraryRecord {
        val usedKeys = buildSet {
            addAll(favoriteKeys)
            addAll(recentKeys)
            playlists.forEach { addAll(it.trackKeys) }
        }
        return copy(tracks = tracks.filterKeys { it in usedKeys })
    }

    private fun MusicTrack.libraryKey(): String = "${id.source.value}:${id.value}"

    private fun TrackId.libraryKey(): String = "${source.value}:$value"

    private fun MusicTrack.toStored(): StoredTrack = StoredTrack(
        source = id.source.value,
        id = id.value,
        name = name,
        artist = artist,
        albumName = albumName,
        albumId = albumId,
        durationMs = durationMs,
        coverUrl = coverUrl,
        qualities = qualities.map { it.id },
        extra = extra,
    )

    private fun StoredTrack.toMusicTrack(): MusicTrack = MusicTrack(
        id = TrackId(source = SourceId(source), value = id),
        name = name,
        artist = artist,
        albumName = albumName,
        albumId = albumId,
        durationMs = durationMs,
        coverUrl = coverUrl,
        qualities = qualities.mapNotNull { quality ->
            AudioQuality.entries.firstOrNull { it.id == quality }
        },
        extra = extra,
    )

    private fun sanitizePlaylistName(value: String): String? =
        value.replace(Regex("""\s+"""), " ").trim().take(PLAYLIST_NAME_LIMIT).ifBlank { null }

    private companion object {
        const val TAG = "MusicLibraryRepository"
        const val RECENT_LIMIT = 100
        const val PLAYLIST_NAME_LIMIT = 40
        val JSON = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}
