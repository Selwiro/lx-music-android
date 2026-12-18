package com.selwiro.lxmusic.data.playback

import android.util.Log
import com.selwiro.lxmusic.core.source.MusicTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.UUID

interface PlaybackUrlCache {
    suspend fun put(track: MusicTrack, quality: String, url: String)

    suspend fun findFallback(track: MusicTrack, preferredQuality: String? = null): String?

    suspend fun clear()
}

object NoOpPlaybackUrlCache : PlaybackUrlCache {
    override suspend fun put(track: MusicTrack, quality: String, url: String) = Unit

    override suspend fun findFallback(
        track: MusicTrack,
        preferredQuality: String?,
    ): String? = null

    override suspend fun clear() = Unit
}

@Serializable
private data class CachedUrlEntry(
    val source: String,
    val trackId: String,
    val name: String,
    val artist: String,
    val quality: String,
    val url: String,
    val cachedAtMs: Long,
)

@Serializable
private data class UrlCacheRecord(
    val entries: List<CachedUrlEntry> = emptyList(),
)

class FilePlaybackUrlCache(
    private val file: File,
    private val clock: () -> Long = System::currentTimeMillis,
    private val json: Json = JSON,
) : PlaybackUrlCache {
    private val mutex = Mutex()
    private var loaded: UrlCacheRecord? = null

    override suspend fun put(track: MusicTrack, quality: String, url: String) {
        if (url.isBlank()) return
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val now = clock()
                val current = loadLocked()
                val valid = current.entries.filterNot { isExpired(it, now) }
                val entry = CachedUrlEntry(
                    source = track.id.source.value,
                    trackId = track.id.value,
                    name = track.name,
                    artist = track.artist,
                    quality = quality,
                    url = url,
                    cachedAtMs = now,
                )
                val entries = listOf(entry) + valid.filterNot {
                    it.source == entry.source &&
                        it.trackId == entry.trackId &&
                        it.quality == entry.quality
                }
                val next = UrlCacheRecord(entries.take(MAX_ENTRIES))
                writeLocked(next)
                loaded = next
            }
        }
    }

    override suspend fun findFallback(
        track: MusicTrack,
        preferredQuality: String?,
    ): String? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val now = clock()
            val valid = loadLocked().entries.filterNot { isExpired(it, now) }
            val source = track.id.source.value
            val trackId = track.id.value
            val exact = valid.filter { it.source == source && it.trackId == trackId }
            val exactMatch = exact.firstOrNull { it.quality == preferredQuality }
                ?: exact.firstOrNull()
            if (exactMatch != null) return@withLock exactMatch.url

            val name = normalize(track.name)
            val artist = normalize(track.artist)
            val sameSong = valid.filter {
                normalize(it.name) == name && normalize(it.artist) == artist
            }
            val crossSourceMatch = sameSong.firstOrNull { it.quality == preferredQuality }
                ?: sameSong.firstOrNull()
            crossSourceMatch?.url
        }
    }

    override suspend fun clear() {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                loaded = UrlCacheRecord()
                if (file.exists() && !file.delete()) {
                    Log.w(TAG, "Failed to delete playback URL cache")
                }
            }
        }
    }

    private fun loadLocked(): UrlCacheRecord {
        loaded?.let { return it }
        if (!file.isFile) {
            return UrlCacheRecord().also { loaded = it }
        }
        val record = try {
            json.decodeFromString(UrlCacheRecord.serializer(), file.readText(Charsets.UTF_8))
        } catch (error: Exception) {
            Log.w(TAG, "Failed to read playback URL cache", error)
            UrlCacheRecord()
        }
        loaded = record
        return record
    }

    private fun writeLocked(record: UrlCacheRecord) {
        if (record.entries.isEmpty()) {
            if (file.exists()) file.delete()
            return
        }
        val parent = file.parentFile
        parent?.mkdirs()
        val temp = File(parent, "${file.name}.${UUID.randomUUID()}.tmp")
        try {
            temp.writeText(json.encodeToString(UrlCacheRecord.serializer(), record), Charsets.UTF_8)
            if (!temp.renameTo(file)) {
                file.delete()
                if (!temp.renameTo(file)) {
                    throw IOException("Failed to replace playback URL cache")
                }
            }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    private fun isExpired(entry: CachedUrlEntry, now: Long): Boolean =
        now - entry.cachedAtMs > MAX_AGE_MS

    private fun normalize(value: String): String =
        value.trim().replace(Regex("""\s+"""), " ").lowercase(Locale.ROOT)

    private companion object {
        const val TAG = "PlaybackUrlCache"
        const val MAX_ENTRIES = 200
        const val MAX_AGE_MS = 24L * 60L * 60L * 1000L
        val JSON = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}
