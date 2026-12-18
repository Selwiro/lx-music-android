package com.selwiro.lxmusic.core.source

import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

class WyMusicSource(
    private val httpClient: OkHttpClient = defaultSearchHttpClient(),
    private val baseUrl: HttpUrl = DEFAULT_BASE_URL,
    private val hotSearchBaseUrl: HttpUrl = DEFAULT_HOT_SEARCH_BASE_URL,
) : MusicSource {
    override val id: SourceId = MusicSources.WY

    override suspend fun hotSearch(): List<String> {
        val url = hotSearchBaseUrl.newBuilder()
            .addQueryParameter("id", "HOT_SEARCH_SONG#@#")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Referer", "https://music.163.com/")
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "WY") as? JsonObject
            ?: throw MusicSourceException("Malformed WY hot search response")
        val code = root.intValue("code")
        if (code != null && code != 200) {
            throw MusicSourceException("WY hot search failed: code $code")
        }
        val groups = root.obj("data")?.array("itemList") ?: return emptyList()
        val words = groups.objects().mapNotNull { it.text("searchWord") }
        return words.normalizeHotWords()
    }

    override suspend fun searchMusic(
        query: String,
        page: Int,
        limit: Int,
    ): SearchPage {
        validateSearchArguments(query, page, limit)
        val url = baseUrl.newBuilder()
            .addQueryParameter("csrf_token", "")
            .addQueryParameter("s", query.trim())
            .addQueryParameter("type", "1")
            .addQueryParameter("offset", ((page - 1) * limit).toString())
            .addQueryParameter("total", "true")
            .addQueryParameter("limit", limit.toString())
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Referer", "https://music.163.com/")
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "WY") as? JsonObject
            ?: throw MusicSourceException("Malformed WY search response")
        val code = root.intValue("code")
        if (code != null && code != 200) {
            throw MusicSourceException("WY search failed: code $code")
        }
        val result = root.obj("result")
            ?: throw MusicSourceException("WY search response is missing result")
        val songs = result.array("songs") ?: return SearchPage(
            source = id,
            items = emptyList(),
            page = page,
            limit = limit,
            total = 0,
        )
        val items = songs.objects().mapNotNull { raw ->
            val songId = raw.text("id") ?: return@mapNotNull null
            val album = raw.obj("album")
            MusicTrack(
                id = TrackId(id, songId),
                name = decodeSearchEntities(raw.text("name")),
                artist = singerNames(raw.array("artists")),
                albumName = decodeSearchEntities(album?.text("name")),
                albumId = album?.text("id"),
                durationMs = (raw.longValue("duration") ?: 0L).coerceAtLeast(0L),
                coverUrl = null,
                // The public search response does not expose per-track quality
                // privileges; playback still resolves against the active source.
                qualities = listOf(
                    AudioQuality.FLAC_24BIT,
                    AudioQuality.FLAC,
                    AudioQuality.HIGH_320,
                    AudioQuality.STANDARD_128,
                ),
            )
        }
        return SearchPage(
            source = id,
            items = items,
            page = page,
            limit = limit,
            total = result.intValue("songCount") ?: items.size,
        )
    }

    companion object {
        private val DEFAULT_BASE_URL = "https://music.163.com/api/search/get/web".toHttpUrl()
        private val DEFAULT_HOT_SEARCH_BASE_URL =
            "https://music.163.com/api/search/chart/detail".toHttpUrl()
        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
    }
}
