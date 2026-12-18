package com.selwiro.lxmusic.core.source

import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.ByteString.Companion.decodeBase64

class KgMusicSource(
    private val httpClient: OkHttpClient = defaultSearchHttpClient(),
    private val baseUrl: HttpUrl = DEFAULT_BASE_URL,
    private val hotSearchBaseUrl: HttpUrl = DEFAULT_HOT_SEARCH_BASE_URL,
    private val chartBaseUrl: HttpUrl = DEFAULT_CHART_BASE_URL,
    private val playlistListBaseUrl: HttpUrl = DEFAULT_PLAYLIST_LIST_BASE_URL,
    private val playlistDetailBaseUrl: HttpUrl = DEFAULT_PLAYLIST_DETAIL_BASE_URL,
    private val lyricsBaseUrl: HttpUrl = DEFAULT_LYRICS_BASE_URL,
) : MusicSource {
    override val id: SourceId = MusicSources.KG

    override suspend fun hotSearch(): List<String> {
        val url = hotSearchBaseUrl.newBuilder()
            .addQueryParameter("signature", "ee44edb9d7155821412d220bcaf509dd")
            .addQueryParameter("appid", "1005")
            .addQueryParameter("clientver", "10026")
            .addQueryParameter("plat", "0")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("dfid", "1ssiv93oVqMp27cirf2CvoF1")
            .header("mid", "156798703528610303473757548878786007104")
            .header("clienttime", (System.currentTimeMillis() / 1000).toString())
            .header("x-router", "msearch.kugou.com")
            .header("user-agent", "Android9-AndroidPhone-10020-130-0-searchrecommendprotocol-wifi")
            .header("kg-rc", "1")
            .header("Accept", "application/json")
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "KG") as? JsonObject
            ?: throw MusicSourceException("Malformed KG hot search response")
        val errorCode = root.intValue("errcode")
        if (errorCode != null && errorCode != 0) {
            throw MusicSourceException("KG hot search failed: code $errorCode")
        }
        val groups = root.obj("data")?.array("list") ?: return emptyList()
        val words = groups.objects().flatMap { group ->
            group.array("keywords")?.objects()
                ?.mapNotNull { it.text("keyword") }
                .orEmpty()
        }
        return words.normalizeHotWords()
    }

    override fun charts(): List<MusicChart> = CHARTS

    override suspend fun chartSongs(chartId: String, limit: Int): List<MusicTrack> {
        val safeLimit = normalizeChartLimit(limit)
        val url = chartBaseUrl.newBuilder()
            .addQueryParameter("version", "9108")
            .addQueryParameter("ranktype", "1")
            .addQueryParameter("plat", "0")
            .addQueryParameter("pagesize", safeLimit.toString())
            .addQueryParameter("area_code", "1")
            .addQueryParameter("page", "1")
            .addQueryParameter("rankid", chartId)
            .addQueryParameter("with_res_tag", "0")
            .addQueryParameter("show_portrait_mv", "1")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "KG", "chart") as? JsonObject
            ?: throw MusicSourceException("Malformed KG chart response")
        val errorCode = root.intValue("errcode")
        if (errorCode != null && errorCode != 0) {
            throw MusicSourceException("KG chart failed: code $errorCode")
        }
        return root.obj("data")?.array("info")?.objects()?.take(safeLimit)?.mapNotNull { raw ->
            raw.toStoreTrack()
        }.orEmpty()
    }

    override suspend fun recommendedPlaylists(limit: Int): List<MusicPlaylist> {
        val safeLimit = normalizePlaylistLimit(limit)
        val url = playlistListBaseUrl.newBuilder()
            .addQueryParameter("json", "true")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "KG", "playlist") as? JsonObject
            ?: throw MusicSourceException("Malformed KG playlist response")
        return root.obj("plist")?.obj("list")?.array("info")?.objects()?.take(safeLimit)?.mapNotNull { raw ->
            val playlistId = raw.text("specialid") ?: return@mapNotNull null
            MusicPlaylist(
                id = playlistId,
                name = decodeSearchEntities(raw.text("specialname")),
                author = decodeSearchEntities(raw.text("username")).orEmpty(),
                trackCount = raw.intValue("songcount") ?: 0,
                coverUrl = raw.text("imgurl"),
            )
        }.orEmpty()
    }

    override suspend fun playlistSongs(playlistId: String, limit: Int): List<MusicTrack> {
        val safeLimit = normalizePlaylistSongLimit(limit)
        val url = playlistDetailBaseUrl.newBuilder()
            .addQueryParameter("specialid", playlistId)
            .addQueryParameter("page", "1")
            .addQueryParameter("pagesize", safeLimit.toString())
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "KG", "playlist") as? JsonObject
            ?: throw MusicSourceException("Malformed KG playlist response")
        return root.obj("data")?.array("info")?.objects()?.take(safeLimit)?.mapNotNull { raw ->
            raw.toStoreTrack()
        }.orEmpty()
    }

    private fun JsonObject.toStoreTrack(): MusicTrack? {
        val songId = text("audio_id") ?: text("album_audio_id") ?: return null
        val hash = text("hash")
        return MusicTrack(
            id = TrackId(id, songId),
            name = decodeSearchEntities(text("songname")),
            artist = array("authors")
                ?.objects()
                ?.mapNotNull { it.text("author_name") }
                ?.filter { it.isNotBlank() }
                ?.joinToString("、")
                .orEmpty(),
            albumName = decodeSearchEntities(text("remark")),
            albumId = text("album_id"),
            durationMs = (longValue("duration") ?: 0L).coerceAtLeast(0L) * 1000L,
            coverUrl = null,
            qualities = CHART_QUALITIES,
            extra = hash?.takeIf { it.isNotBlank() }?.let { mapOf("hash" to it) } ?: emptyMap(),
        )
    }

    override suspend fun lyrics(track: MusicTrack): Lyrics {
        val searchUrl = lyricsBaseUrl.newBuilder()
            .addPathSegment("search")
            .addQueryParameter("ver", "1")
            .addQueryParameter("man", "yes")
            .addQueryParameter("client", "pc")
            .addQueryParameter("keyword", track.name)
            .addQueryParameter("hash", track.extra["hash"].orEmpty())
            .addQueryParameter("timelength", (track.durationMs / 1000L).coerceAtLeast(0L).toString())
            .addQueryParameter("lrctxt", "1")
            .build()
        val searchRoot = executeSearchJsonRequest(
            httpClient = httpClient,
            request = Request.Builder()
                .url(searchUrl)
                .header("KG-RC", "1")
                .header("KG-THash", "expand_search_manager.cpp:852736169:451")
                .header("User-Agent", "KuGou2012-9020-ExpandSearchManager")
                .get()
                .build(),
            sourceName = "KG",
            requestType = "lyrics",
        ) as? JsonObject ?: throw MusicSourceException("Malformed KG lyrics response")
        val candidate = searchRoot.array("candidates")?.objects()?.firstOrNull() ?: return Lyrics.Empty
        val lyricId = candidate.text("id") ?: return Lyrics.Empty
        val accessKey = candidate.text("accesskey") ?: return Lyrics.Empty
        val downloadUrl = lyricsBaseUrl.newBuilder()
            .addPathSegment("download")
            .addQueryParameter("ver", "1")
            .addQueryParameter("client", "pc")
            .addQueryParameter("id", lyricId)
            .addQueryParameter("accesskey", accessKey)
            .addQueryParameter("fmt", "lrc")
            .addQueryParameter("charset", "utf8")
            .build()
        val downloadRoot = executeSearchJsonRequest(
            httpClient = httpClient,
            request = Request.Builder()
                .url(downloadUrl)
                .header("KG-RC", "1")
                .header("KG-THash", "expand_search_manager.cpp:852736169:451")
                .header("User-Agent", "KuGou2012-9020-ExpandSearchManager")
                .get()
                .build(),
            sourceName = "KG",
            requestType = "lyrics",
        ) as? JsonObject ?: throw MusicSourceException("Malformed KG lyrics response")
        val content = downloadRoot.text("content") ?: return Lyrics.Empty
        val lrcText = content.decodeBase64()?.toByteArray()?.toString(Charsets.UTF_8) ?: content
        return LrcParser.parse(lrcText)
    }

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
        private val DEFAULT_HOT_SEARCH_BASE_URL =
            "https://gateway.kugou.com/api/v3/search/hot_tab".toHttpUrl()
        private val DEFAULT_CHART_BASE_URL = "https://mobiles.kugou.com/api/v3/rank/song".toHttpUrl()
        private val DEFAULT_PLAYLIST_LIST_BASE_URL = "https://m.kugou.com/plist/index".toHttpUrl()
        private val DEFAULT_PLAYLIST_DETAIL_BASE_URL =
            "https://mobiles.kugou.com/api/v5/special/song".toHttpUrl()
        private val DEFAULT_LYRICS_BASE_URL = "https://lyrics.kugou.com".toHttpUrl()
        private val CHARTS = listOf(
            MusicChart("8888", "TOP500"),
            MusicChart("6666", "飙升榜"),
            MusicChart("52144", "抖音热歌榜"),
            MusicChart("31308", "内地榜"),
            MusicChart("31310", "欧美榜"),
            MusicChart("33160", "电音榜"),
        )
        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; WOW64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/69.0.3497.100 Safari/537.36"
    }
}
