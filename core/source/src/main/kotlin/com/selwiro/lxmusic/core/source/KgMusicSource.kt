package com.selwiro.lxmusic.core.source

import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

class KgMusicSource(
    private val httpClient: OkHttpClient = defaultSearchHttpClient(),
    private val baseUrl: HttpUrl = DEFAULT_BASE_URL,
) : MusicSource {
    override val id: SourceId = MusicSources.KG

    override suspend fun searchMusic(
        query: String,
        page: Int,
        limit: Int,
    ): SearchPage {
        validateSearchArguments(query, page, limit)
        val url = baseUrl.newBuilder()
            .addQueryParameter("keyword", query.trim())
            .addQueryParameter("page", page.toString())
            .addQueryParameter("pagesize", limit.toString())
            .addQueryParameter("userid", "0")
            .addQueryParameter("clientver", "")
            .addQueryParameter("platform", "WebFilter")
            .addQueryParameter("filter", "2")
            .addQueryParameter("iscorrection", "1")
            .addQueryParameter("privilege_filter", "0")
            .addQueryParameter("area_code", "1")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "KG") as? JsonObject
            ?: throw MusicSourceException("Malformed KG search response")
        val errorCode = root.longValue("error_code")
        if (errorCode != null && errorCode != 0L) {
            val message = root.text("error_msg") ?: errorCode.toString()
            throw MusicSourceException("KG search failed: $message")
        }
        val data = root.obj("data") ?: throw MusicSourceException("KG search response is missing data")
        val lists = data.array("lists") ?: throw MusicSourceException("KG search response is missing lists")
        val items = mutableListOf<MusicTrack>()
        val seen = mutableSetOf<String>()
        lists.objects().forEach { raw ->
            appendTrack(raw, seen, items)
            raw.array("Grp")?.objects()?.forEach { grouped ->
                appendTrack(grouped, seen, items)
            }
        }
        return SearchPage(
            source = id,
            items = items,
            page = page,
            limit = limit,
            total = data.intValue("total") ?: items.size,
        )
    }

    private fun appendTrack(
        raw: JsonObject,
        seen: MutableSet<String>,
        items: MutableList<MusicTrack>,
    ) {
        val songId = raw.text("Audioid") ?: raw.text("EMixSongID") ?: return
        val fileHash = raw.text("FileHash").orEmpty()
        if (!seen.add(songId + fileHash)) return
        val baseName = decodeSearchEntities(raw.text("OriSongName") ?: raw.text("SongName"))
        val suffix = raw.text("Suffix")?.takeIf { it.isNotBlank() }
        val name = if (suffix != null) "$baseName $suffix" else baseName
        val qualitySet = buildSet {
            if ((raw.longValue("FileSize") ?: 0L) > 0L) add(AudioQuality.STANDARD_128)
            if ((raw.longValue("HQFileSize") ?: 0L) > 0L) add(AudioQuality.HIGH_320)
            if ((raw.longValue("SQFileSize") ?: 0L) > 0L) add(AudioQuality.FLAC)
            if ((raw.longValue("ResFileSize") ?: 0L) > 0L) add(AudioQuality.FLAC_24BIT)
        }
        val extras = buildMap {
            if (fileHash.isNotBlank()) put("hash", fileHash)
        }
        items += MusicTrack(
            id = TrackId(id, songId),
            name = name,
            artist = singerNames(raw.array("Singers")),
            albumName = decodeSearchEntities(raw.text("AlbumName")),
            albumId = raw.text("AlbumID"),
            durationMs = (raw.longValue("Duration") ?: 0L).coerceAtLeast(0L) * 1000L,
            coverUrl = null,
            qualities = AudioQuality.entries.filter { it in qualitySet },
            extra = extras,
        )
    }

    companion object {
        private val DEFAULT_BASE_URL = "https://songsearch.kugou.com/song_search_v2".toHttpUrl()
        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; WOW64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/69.0.3497.100 Safari/537.36"
    }
}
