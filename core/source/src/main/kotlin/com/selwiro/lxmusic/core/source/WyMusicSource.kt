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
    private val chartBaseUrl: HttpUrl = DEFAULT_CHART_BASE_URL,
    private val playlistListBaseUrl: HttpUrl = DEFAULT_PLAYLIST_LIST_BASE_URL,
    private val playlistDetailBaseUrl: HttpUrl = DEFAULT_PLAYLIST_DETAIL_BASE_URL,
    private val lyricsBaseUrl: HttpUrl = DEFAULT_LYRICS_BASE_URL,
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

    override fun charts(): List<MusicChart> = CHARTS

    override suspend fun chartSongs(chartId: String, limit: Int): List<MusicTrack> {
        val safeLimit = normalizeChartLimit(limit)
        val url = chartBaseUrl.newBuilder()
            .addQueryParameter("id", chartId)
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Referer", "https://music.163.com/")
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "WY", "chart") as? JsonObject
            ?: throw MusicSourceException("Malformed WY chart response")
        val code = root.intValue("code")
        if (code != null && code != 200) {
            throw MusicSourceException("WY chart failed: code $code")
        }
        val playlist = root.obj("playlist") ?: root.obj("result") ?: return emptyList()
        val tracks = playlist.array("tracks") ?: return emptyList()
        return tracks.objects().take(safeLimit).mapNotNull { raw -> raw.toWyTrack() }.orEmpty()
    }

    override suspend fun recommendedPlaylists(limit: Int): List<MusicPlaylist> {
        val safeLimit = normalizePlaylistLimit(limit)
        val url = playlistListBaseUrl.newBuilder()
            .addQueryParameter("cat", "全部")
            .addQueryParameter("order", "hot")
            .addQueryParameter("offset", "0")
            .addQueryParameter("limit", safeLimit.toString())
            .addQueryParameter("total", "true")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Referer", "https://music.163.com/")
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "WY", "playlist") as? JsonObject
            ?: throw MusicSourceException("Malformed WY playlist response")
        return root.array("playlists")?.objects()?.take(safeLimit)?.mapNotNull { raw ->
            val playlistId = raw.text("id") ?: return@mapNotNull null
            MusicPlaylist(
                id = playlistId,
                name = decodeSearchEntities(raw.text("name")),
                author = decodeSearchEntities(raw.obj("creator")?.text("nickname")).orEmpty(),
                trackCount = raw.intValue("trackCount") ?: 0,
                coverUrl = raw.text("coverImgUrl"),
            )
        }.orEmpty()
    }

    override suspend fun playlistSongs(playlistId: String, limit: Int): List<MusicTrack> {
        val safeLimit = normalizePlaylistSongLimit(limit)
        val url = playlistDetailBaseUrl.newBuilder()
            .addQueryParameter("id", playlistId)
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Referer", "https://music.163.com/")
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "WY", "playlist") as? JsonObject
            ?: throw MusicSourceException("Malformed WY playlist response")
        val code = root.intValue("code")
        if (code != null && code != 200) {
            throw MusicSourceException("WY playlist failed: code $code")
        }
        val playlist = root.obj("playlist") ?: root.obj("result") ?: return emptyList()
        val tracks = playlist.array("tracks") ?: return emptyList()
        return tracks.objects().take(safeLimit).mapNotNull { raw -> raw.toWyTrack() }.orEmpty()
    }

    private fun JsonObject.toWyTrack(): MusicTrack? {
        val songId = text("id") ?: return null
        val album = obj("album")
        return MusicTrack(
            id = TrackId(id, songId),
            name = decodeSearchEntities(text("name")),
            artist = singerNames(array("artists")),
            albumName = decodeSearchEntities(album?.text("name")),
            albumId = album?.text("id"),
            durationMs = (longValue("duration") ?: 0L).coerceAtLeast(0L),
            coverUrl = album?.text("picUrl") ?: album?.text("blurPicUrl"),
            qualities = CHART_QUALITIES,
        )
    }

    override suspend fun lyrics(track: MusicTrack): Lyrics {
        val url = lyricsBaseUrl.newBuilder()
            .addQueryParameter("id", track.id.value)
            .addQueryParameter("lv", "-1")
            .addQueryParameter("kv", "-1")
            .addQueryParameter("tv", "-1")
            .addQueryParameter("rv", "-1")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Referer", "https://music.163.com/")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "WY", "lyrics") as? JsonObject
            ?: throw MusicSourceException("Malformed WY lyrics response")
        val code = root.intValue("code")
        if (code != null && code != 200) {
            throw MusicSourceException("WY lyrics failed: code $code")
        }
        val lyric = root.obj("lrc")?.text("lyric")?.takeIf { it.isNotBlank() }
            ?: return Lyrics.Empty
        val translation = root.obj("tlyric")?.text("lyric")?.takeIf { it.isNotBlank() }
        val romanization = root.obj("romalrc")?.text("lyric")?.takeIf { it.isNotBlank() }
        return LrcParser.parse(lyric, translation, romanization)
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
        private val DEFAULT_CHART_BASE_URL =
            "https://music.163.com/api/playlist/detail".toHttpUrl()
        private val DEFAULT_PLAYLIST_LIST_BASE_URL =
            "https://music.163.com/api/playlist/list".toHttpUrl()
        private val DEFAULT_PLAYLIST_DETAIL_BASE_URL =
            "https://music.163.com/api/playlist/detail".toHttpUrl()
        private val DEFAULT_LYRICS_BASE_URL =
            "https://music.163.com/api/song/lyric".toHttpUrl()
        private val CHARTS = listOf(
            MusicChart("3778678", "热歌榜"),
            MusicChart("3779629", "新歌榜"),
            MusicChart("19723756", "飙升榜"),
            MusicChart("2884035", "原创榜"),
            MusicChart("1978921795", "电音榜"),
            MusicChart("2809513713", "欧美热歌榜"),
        )
        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
    }
}
