package com.selwiro.lxmusic.core.source

@JvmInline
value class SourceId(val value: String)

object MusicSources {
    val ALL = SourceId("all")
    val KW = SourceId("kw")
    val KG = SourceId("kg")
    val TX = SourceId("tx")
    val WY = SourceId("wy")
    val MG = SourceId("mg")
}

data class TrackId(
    val source: SourceId,
    val value: String,
)

enum class AudioQuality(val id: String) {
    FLAC_24BIT("flac24bit"),
    FLAC("flac"),
    WAV("wav"),
    APE("ape"),
    HIGH_320("320k"),
    STANDARD_192("192k"),
    STANDARD_128("128k"),
}

data class MusicTrack(
    val id: TrackId,
    val name: String,
    val artist: String,
    val albumName: String,
    val albumId: String?,
    val durationMs: Long,
    val coverUrl: String?,
    val qualities: List<AudioQuality>,
    val extra: Map<String, String> = emptyMap(),
)

data class SearchPage(
    val source: SourceId,
    val items: List<MusicTrack>,
    val page: Int,
    val limit: Int,
    val total: Int,
    val hasMore: Boolean = page.toLong() * limit < total,
)

interface MusicSource {
    val id: SourceId

    suspend fun searchMusic(
        query: String,
        page: Int = 1,
        limit: Int = DEFAULT_SEARCH_LIMIT,
    ): SearchPage

    suspend fun hotSearch(): List<String> = emptyList()

    fun charts(): List<MusicChart> = emptyList()

    suspend fun chartSongs(
        chartId: String,
        limit: Int = DEFAULT_CHART_LIMIT,
    ): List<MusicTrack> = emptyList()

    suspend fun recommendedPlaylists(
        limit: Int = DEFAULT_PLAYLIST_LIMIT,
    ): List<MusicPlaylist> = emptyList()

    suspend fun playlistSongs(
        playlistId: String,
        limit: Int = DEFAULT_PLAYLIST_SONG_LIMIT,
    ): List<MusicTrack> = emptyList()

    suspend fun lyrics(track: MusicTrack): Lyrics = Lyrics.Empty

    companion object {
        const val DEFAULT_SEARCH_LIMIT = 30
        const val MAX_SEARCH_LIMIT = 100
        const val DEFAULT_HOT_SEARCH_LIMIT = 12
        const val DEFAULT_CHART_LIMIT = 50
        const val MAX_CHART_LIMIT = 100
        const val DEFAULT_PLAYLIST_LIMIT = 20
        const val MAX_PLAYLIST_LIMIT = 50
        const val DEFAULT_PLAYLIST_SONG_LIMIT = 100
        const val MAX_PLAYLIST_SONG_LIMIT = 200
    }
}

class MusicSourceException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
