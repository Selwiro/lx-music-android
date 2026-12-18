package com.selwiro.lxmusic.core.source

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest

class MgMusicSource(
    private val httpClient: OkHttpClient = defaultSearchHttpClient(),
    private val baseUrl: HttpUrl = DEFAULT_BASE_URL,
    private val hotSearchBaseUrl: HttpUrl = DEFAULT_HOT_SEARCH_BASE_URL,
    private val chartBaseUrl: HttpUrl = DEFAULT_CHART_BASE_URL,
    private val playlistListBaseUrl: HttpUrl = DEFAULT_PLAYLIST_LIST_BASE_URL,
    private val playlistDetailBaseUrl: HttpUrl = DEFAULT_PLAYLIST_DETAIL_BASE_URL,
) : MusicSource {
    override val id: SourceId = MusicSources.MG

    override suspend fun hotSearch(): List<String> {
        val request = Request.Builder()
            .url(hotSearchBaseUrl)
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "MG") as? JsonObject
            ?: throw MusicSourceException("Malformed MG hot search response")
        val code = root.text("code")
        if (code != "000000") {
            throw MusicSourceException("MG hot search failed: ${root.text("info") ?: code ?: "unknown error"}")
        }
        val groups = root.obj("data")?.array("hotwords") ?: return emptyList()
        val words = groups.objects().flatMap { group ->
            group.array("hotwordList")?.objects()
                ?.filter { it.text("resourceType") == "song" }
                ?.mapNotNull { it.text("word") }
                .orEmpty()
        }
        return words.normalizeHotWords()
    }

    override fun charts(): List<MusicChart> = CHARTS

    override suspend fun chartSongs(chartId: String, limit: Int): List<MusicTrack> {
        val safeLimit = normalizeChartLimit(limit)
        val url = chartBaseUrl.newBuilder()
            .addQueryParameter("columnId", chartId)
            .addQueryParameter("needAll", "0")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Referer", "https://app.c.nf.migu.cn/")
            .header("channel", "0146921")
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "MG", "chart") as? JsonObject
            ?: throw MusicSourceException("Malformed MG chart response")
        val code = root.text("code")
        if (code != "000000") {
            throw MusicSourceException("MG chart failed: ${root.text("info") ?: code ?: "unknown error"}")
        }
        val contents = root.obj("columnInfo")?.array("contents") ?: return emptyList()
        return contents.objects().take(safeLimit).mapNotNull { entry ->
            val raw = entry.obj("objectInfo") ?: return@mapNotNull null
            val songId = raw.text("songId") ?: return@mapNotNull null
            val extras = buildMap {
                raw.text("copyrightId")?.let { put("copyrightId", it) }
                raw.text("lrcUrl")?.takeIf { it.isNotBlank() }?.let { put("lrcUrl", it) }
                raw.text("mrcUrl")?.takeIf { it.isNotBlank() }?.let { put("mrcUrl", it) }
                raw.text("trcUrl")?.takeIf { it.isNotBlank() }?.let { put("trcUrl", it) }
            }
            MusicTrack(
                id = TrackId(id, songId),
                name = decodeSearchEntities(raw.text("songName") ?: raw.text("name")),
                artist = decodeSearchEntities(raw.text("singer")).replace("|", "、"),
                albumName = decodeSearchEntities(raw.text("album")),
                albumId = raw.text("albumId"),
                durationMs = chartDurationMs(raw),
                coverUrl = chartCoverUrl(raw),
                qualities = CHART_QUALITIES,
                extra = extras,
            )
        }.orEmpty()
    }

    override suspend fun recommendedPlaylists(limit: Int): List<MusicPlaylist> {
        val safeLimit = normalizePlaylistLimit(limit)
        val url = playlistListBaseUrl.newBuilder()
            .addQueryParameter("pageNumber", "1")
            .addQueryParameter("templateVersion", "2")
            .addQueryParameter("tagId", "1000001672")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Referer", "https://m.music.migu.cn/")
            .header("channel", "0146921")
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "MG", "playlist") as? JsonObject
            ?: throw MusicSourceException("Malformed MG playlist response")
        val code = root.text("code")
        if (code != "000000") {
            throw MusicSourceException("MG playlist failed: ${root.text("info") ?: code ?: "unknown error"}")
        }
        val playlists = mutableListOf<MusicPlaylist>()
        val seen = mutableSetOf<String>()
        collectPlaylists(root, safeLimit, playlists, seen)
        return playlists
    }

    override suspend fun playlistSongs(playlistId: String, limit: Int): List<MusicTrack> {
        val safeLimit = normalizePlaylistSongLimit(limit)
        val url = playlistDetailBaseUrl.newBuilder()
            .addQueryParameter("pageNo", "1")
            .addQueryParameter("pageSize", safeLimit.toString())
            .addQueryParameter("playlistId", playlistId)
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Referer", "https://m.music.migu.cn/")
            .header("channel", "0146921")
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "MG", "playlist") as? JsonObject
            ?: throw MusicSourceException("Malformed MG playlist response")
        val code = root.text("code")
        if (code != "000000") {
            throw MusicSourceException("MG playlist failed: ${root.text("info") ?: code ?: "unknown error"}")
        }
        val songs = root.obj("data")?.array("songList") ?: return emptyList()
        return songs.objects().take(safeLimit).mapNotNull { raw ->
            val songId = raw.text("songId") ?: return@mapNotNull null
            val extras = buildMap {
                raw.text("copyrightId")?.let { put("copyrightId", it) }
                raw.text("lrcUrl")?.takeIf { it.isNotBlank() }?.let { put("lrcUrl", it) }
                raw.text("mrcUrl")?.takeIf { it.isNotBlank() }?.let { put("mrcUrl", it) }
            }
            MusicTrack(
                id = TrackId(id, songId),
                name = decodeSearchEntities(raw.text("songName")),
                artist = singerNames(raw.array("singerList")),
                albumName = decodeSearchEntities(raw.text("album")),
                albumId = raw.text("albumId"),
                durationMs = (raw.longValue("duration") ?: 0L).coerceAtLeast(0L) * 1000L,
                coverUrl = coverUrl(raw),
                qualities = CHART_QUALITIES,
                extra = extras,
            )
        }.orEmpty()
    }

    override suspend fun lyrics(track: MusicTrack): Lyrics {
        val rawUrl = track.extra["lrcUrl"]?.takeIf { it.isNotBlank() } ?: return Lyrics.Empty
        val url = try {
            resolveLyricUrl(rawUrl).toHttpUrl()
        } catch (error: IllegalArgumentException) {
            return Lyrics.Empty
        }
        val request = Request.Builder()
            .url(url)
            .header("Referer", "https://m.music.migu.cn/")
            .header("Accept", "*/*")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val text = executeSearchTextRequest(httpClient, request, "MG", "lyrics")
        return LrcParser.parse(text)
    }

    private fun resolveLyricUrl(value: String): String = when {
        value.startsWith("http://") || value.startsWith("https://") -> value
        value.startsWith("//") -> "https:$value"
        else -> "https://d.musicapp.migu.cn$value"
    }

    private fun collectPlaylists(
        element: JsonElement,
        limit: Int,
        target: MutableList<MusicPlaylist>,
        seen: MutableSet<String>,
    ) {
        if (target.size >= limit) return
        when (element) {
            is JsonObject -> {
                val action = element.text("actionUrl") ?: element.text("action")
                if (action != null && action.contains("song-list-info?id=")) {
                    val playlistId = action.substringAfter("song-list-info?id=").substringBefore("&")
                    val name = element.text("title") ?: element.text("name") ?: element.text("txt")
                    if (playlistId.isNotBlank() && name != null && seen.add(playlistId)) {
                        target += MusicPlaylist(
                            id = playlistId,
                            name = decodeSearchEntities(name),
                            coverUrl = element.text("imageUrl")
                                ?: element.text("img")
                                ?: element.text("img2"),
                        )
                    }
                }
                element.values.forEach { collectPlaylists(it, limit, target, seen) }
            }
            is JsonArray -> element.forEach { collectPlaylists(it, limit, target, seen) }
            else -> Unit
        }
    }

    private fun chartDurationMs(raw: JsonObject): Long {
        val text = raw.text("length") ?: return 0L
        val parts = text.split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]).coerceAtLeast(0L) * 1000L
            2 -> (parts[0] * 60 + parts[1]).coerceAtLeast(0L) * 1000L
            else -> text.toLongOrNull()?.coerceAtLeast(0L)?.times(1000L) ?: 0L
        }
    }

    private fun chartCoverUrl(raw: JsonObject): String? {
        val images = raw.array("albumImgs")?.objects().orEmpty()
        val preferred = images.firstOrNull { it.text("imgSizeType") == "02" } ?: images.firstOrNull()
        return preferred?.text("img")?.takeIf { it.isNotBlank() }
    }

    override suspend fun searchMusic(
        query: String,
        page: Int,
        limit: Int,
    ): SearchPage {
        validateSearchArguments(query, page, limit)
        val keyword = query.trim()
        val timestamp = System.currentTimeMillis().toString()
        val sign = md5Hex(
            keyword + SIGNATURE_MD5 + SIGNATURE_SUFFIX + DEVICE_ID + timestamp,
        )
        val url = baseUrl.newBuilder()
            .addQueryParameter("isCorrect", "0")
            .addQueryParameter("isCopyright", "1")
            .addQueryParameter("searchSwitch", SEARCH_SWITCH)
            .addQueryParameter("pageSize", limit.toString())
            .addQueryParameter("text", keyword)
            .addQueryParameter("pageNo", page.toString())
            .addQueryParameter("sort", "0")
            .addQueryParameter("sid", "USS")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("uiVersion", "A_music_3.6.1")
            .header("deviceId", DEVICE_ID)
            .header("timestamp", timestamp)
            .header("sign", sign)
            .header("channel", "0146921")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "MG") as? JsonObject
            ?: throw MusicSourceException("Malformed MG search response")
        val code = root.text("code")
        if (code != "000000") {
            throw MusicSourceException("MG search failed: ${root.text("info") ?: code ?: "unknown error"}")
        }
        val payload = root.obj("songResultData")
            ?: throw MusicSourceException("MG search response is missing songResultData")
        val groups = payload.array("resultList")
            ?: throw MusicSourceException("MG search response is missing resultList")
        val items = mutableListOf<MusicTrack>()
        val seen = mutableSetOf<String>()
        groups.forEach groupLoop@{ group ->
            val groupItems = group as? JsonArray ?: return@groupLoop
            groupItems.forEach itemLoop@{ element ->
                val raw = element as? JsonObject ?: return@itemLoop
                val songId = raw.text("songId") ?: return@itemLoop
                val copyrightId = raw.text("copyrightId") ?: return@itemLoop
                if (!seen.add(copyrightId)) return@itemLoop
                val qualitySet = buildSet {
                    raw.array("audioFormats")?.objects()?.forEach { format ->
                        when (format.text("formatType")) {
                            "PQ" -> add(AudioQuality.STANDARD_128)
                            "HQ" -> add(AudioQuality.HIGH_320)
                            "SQ" -> add(AudioQuality.FLAC)
                            "ZQ24" -> add(AudioQuality.FLAC_24BIT)
                        }
                    }
                }
                val extras = buildMap {
                    put("copyrightId", copyrightId)
                    raw.text("lrcUrl")?.takeIf { it.isNotBlank() }?.let { put("lrcUrl", it) }
                    raw.text("mrcUrl")?.takeIf { it.isNotBlank() }?.let { put("mrcUrl", it) }
                    raw.text("trcUrl")?.takeIf { it.isNotBlank() }?.let { put("trcUrl", it) }
                }
                items += MusicTrack(
                    id = TrackId(id, songId),
                    name = decodeSearchEntities(raw.text("name") ?: raw.text("songName")),
                    artist = singerNames(raw.array("singerList")),
                    albumName = decodeSearchEntities(raw.text("album")),
                    albumId = raw.text("albumId"),
                    durationMs = (raw.longValue("duration") ?: 0L).coerceAtLeast(0L) * 1000L,
                    coverUrl = coverUrl(raw),
                    qualities = AudioQuality.entries.filter { it in qualitySet },
                    extra = extras,
                )
            }
        }
        return SearchPage(
            source = id,
            items = items,
            page = page,
            limit = limit,
            total = payload.intValue("totalCount") ?: root.intValue("resultNum") ?: items.size,
        )
    }

    private fun coverUrl(raw: JsonObject): String? {
        val path = listOf("img3", "img2", "img1")
            .mapNotNull { raw.text(it)?.takeIf { value -> value.isNotBlank() } }
            .firstOrNull()
            ?: return null
        return when {
            path.startsWith("http://") || path.startsWith("https://") -> path
            path.startsWith("//") -> "https:$path"
            else -> "https://d.musicapp.migu.cn$path"
        }
    }

    companion object {
        private val DEFAULT_BASE_URL =
            "https://jadeite.migu.cn/music_search/v3/search/searchAll".toHttpUrl()
        private val DEFAULT_HOT_SEARCH_BASE_URL =
            "https://jadeite.migu.cn/music_search/v3/search/hotword".toHttpUrl()
        private val DEFAULT_CHART_BASE_URL =
            "https://app.c.nf.migu.cn/MIGUM2.0/v1.0/content/querycontentbyId.do".toHttpUrl()
        private val DEFAULT_PLAYLIST_LIST_BASE_URL =
            "https://app.c.nf.migu.cn/pc/v1.0/template/musiclistplaza-listbytag/release".toHttpUrl()
        private val DEFAULT_PLAYLIST_DETAIL_BASE_URL =
            "https://app.c.nf.migu.cn/MIGUM3.0/resource/playlist/song/v2.0".toHttpUrl()
        private val CHARTS = listOf(
            MusicChart("27553319", "新歌榜"),
            MusicChart("27186466", "热歌榜"),
            MusicChart("27553408", "原创榜"),
            MusicChart("23189800", "港台榜"),
            MusicChart("23189399", "内地榜"),
            MusicChart("19190036", "欧美榜"),
        )
        private const val DEVICE_ID = "963B7AA0D21511ED807EE5846EC87D20"
        private const val SIGNATURE_MD5 = "6cdc72a439cef99a3418d2a78aa28c73"
        private const val SIGNATURE_SUFFIX = "yyapp2d16148780a1dcc7408e06336b98cfd50"
        private const val SEARCH_SWITCH =
            """{"song":1,"album":0,"singer":0,"tagSong":1,"mvSong":0,"bestShow":1,"songlist":0,"lyricSong":0}"""
        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Linux; U; Android 11.0.0; zh-cn; MI 11 Build/OPR1.170623.032) AppleWebKit/534.30 (KHTML, like Gecko) Version/4.0 Mobile Safari/534.30"

        private fun md5Hex(input: String): String =
            MessageDigest.getInstance("MD5")
                .digest(input.toByteArray(Charsets.UTF_8))
                .joinToString(separator = "") { byte ->
                    byte.toUByte().toString(16).padStart(2, '0')
                }
    }
}
