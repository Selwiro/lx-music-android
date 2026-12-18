package com.selwiro.lxmusic.core.source

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okio.ByteString
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import kotlin.random.Random

class TxMusicSource(
    private val httpClient: OkHttpClient = defaultSearchHttpClient(),
    private val baseUrl: HttpUrl = DEFAULT_BASE_URL,
    private val hotSearchBaseUrl: HttpUrl = DEFAULT_HOT_SEARCH_BASE_URL,
    private val chartBaseUrl: HttpUrl = DEFAULT_CHART_BASE_URL,
    private val playlistListBaseUrl: HttpUrl = DEFAULT_PLAYLIST_LIST_BASE_URL,
    private val playlistDetailBaseUrl: HttpUrl = DEFAULT_PLAYLIST_DETAIL_BASE_URL,
    private val lyricsBaseUrl: HttpUrl = DEFAULT_LYRICS_BASE_URL,
) : MusicSource {
    override val id: SourceId = MusicSources.TX

    override suspend fun hotSearch(): List<String> {
        val payload = buildJsonObject {
            put(
                "comm",
                buildJsonObject {
                    put("ct", "19")
                    put("cv", "1803")
                    put("guid", "0")
                    put("patch", "118")
                    put("psrf_access_token_expiresAt", 0)
                    put("psrf_qqaccess_token", "")
                    put("psrf_qqopenid", "")
                    put("psrf_qqunionid", "")
                    put("tmeAppID", "qqmusic")
                    put("tmeLoginType", 0)
                    put("uin", "0")
                    put("wid", "0")
                },
            )
            put(
                "hotkey",
                buildJsonObject {
                    put("method", "GetHotkeyForQQMusicPC")
                    put("module", "tencent_musicsoso_hotkey.HotkeyService")
                    put(
                        "param",
                        buildJsonObject {
                            put("search_id", "")
                            put("uin", 0)
                        },
                    )
                },
            )
        }.toString()
        val request = Request.Builder()
            .url(hotSearchBaseUrl)
            .header("Referer", "https://y.qq.com/portal/player.html")
            .header("Accept", "application/json")
            .header("User-Agent", "Mozilla/5.0")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "TX") as? JsonObject
            ?: throw MusicSourceException("Malformed TX hot search response")
        if (root.intValue("code")?.let { it != 0 } == true) {
            throw MusicSourceException("TX hot search failed: ${root.text("message") ?: "code ${root.text("code")}"}")
        }
        val hotkey = root.obj("hotkey") ?: return emptyList()
        if (hotkey.intValue("code")?.let { it != 0 } == true) {
            throw MusicSourceException(
                "TX hot search failed: ${hotkey.text("message") ?: "code ${hotkey.text("code")}"}",
            )
        }
        val words = hotkey.obj("data")?.array("vec_hotkey")
            ?.objects()
            ?.mapNotNull { it.text("query") }
            .orEmpty()
        return words.normalizeHotWords()
    }

    override fun charts(): List<MusicChart> = CHARTS

    override suspend fun chartSongs(chartId: String, limit: Int): List<MusicTrack> {
        val safeLimit = normalizeChartLimit(limit)
        val payload = buildJsonObject {
            put(
                "toplist",
                buildJsonObject {
                    put("module", "musicToplist.ToplistInfoServer")
                    put("method", "GetDetail")
                    put(
                        "param",
                        buildJsonObject {
                            val topId = chartId.toIntOrNull()
                            if (topId != null) put("topid", topId) else put("topid", chartId)
                            put("num", safeLimit)
                        },
                    )
                },
            )
            put(
                "comm",
                buildJsonObject {
                    put("uin", 0)
                    put("format", "json")
                    put("ct", 20)
                    put("cv", 1859)
                },
            )
        }.toString()
        val request = Request.Builder()
            .url(chartBaseUrl)
            .header("Accept", "application/json")
            .header("User-Agent", "Mozilla/5.0 (compatible; MSIE 9.0; Windows NT 6.1; WOW64; Trident/5.0)")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "TX", "chart") as? JsonObject
            ?: throw MusicSourceException("Malformed TX chart response")
        if (root.intValue("code")?.let { it != 0 } == true) {
            throw MusicSourceException("TX chart failed: ${root.text("message") ?: "code ${root.text("code")}"}")
        }
        val toplist = root.obj("toplist") ?: return emptyList()
        if (toplist.intValue("code")?.let { it != 0 } == true) {
            throw MusicSourceException("TX chart failed: ${toplist.text("message") ?: "code ${toplist.text("code")}"}")
        }
        val songs = toplist.obj("data")?.array("songInfoList") ?: return emptyList()
        return songs.objects().take(safeLimit).mapNotNull { raw -> raw.toTxTrack() }.orEmpty()
    }

    override suspend fun recommendedPlaylists(limit: Int): List<MusicPlaylist> {
        val safeLimit = normalizePlaylistLimit(limit)
        val data = buildJsonObject {
            put(
                "comm",
                buildJsonObject {
                    put("cv", 1602)
                    put("ct", 20)
                },
            )
            put(
                "playlist",
                buildJsonObject {
                    put("method", "get_category_content")
                    put(
                        "param",
                        buildJsonObject {
                            put("titleid", 3)
                            put("caller", "0")
                            put("category_id", 3)
                            put("size", safeLimit)
                            put("page", 0)
                            put("use_page", 1)
                        },
                    )
                    put("module", "playlist.PlayListCategoryServer")
                },
            )
        }.toString()
        val url = playlistListBaseUrl.newBuilder()
            .addQueryParameter("loginUin", "0")
            .addQueryParameter("hostUin", "0")
            .addQueryParameter("format", "json")
            .addQueryParameter("inCharset", "utf-8")
            .addQueryParameter("outCharset", "utf-8")
            .addQueryParameter("notice", "0")
            .addQueryParameter("platform", "wk_v15.json")
            .addQueryParameter("needNewCode", "0")
            .addQueryParameter("data", data)
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "TX", "playlist") as? JsonObject
            ?: throw MusicSourceException("Malformed TX playlist response")
        if (root.intValue("code")?.let { it != 0 } == true) {
            throw MusicSourceException("TX playlist failed: ${root.text("message") ?: "code ${root.text("code")}"}")
        }
        val contentType = root.obj("playlist")?.obj("data")?.obj("content") ?: return emptyList()
        return contentType.array("v_item")?.objects()?.take(safeLimit)?.mapNotNull { raw ->
            val basic = raw.obj("basic") ?: return@mapNotNull null
            val playlistId = basic.text("tid") ?: return@mapNotNull null
            val cover = basic.obj("cover")
            MusicPlaylist(
                id = playlistId,
                name = decodeSearchEntities(basic.text("title")),
                author = decodeSearchEntities(basic.obj("creator")?.text("nick")).orEmpty(),
                trackCount = basic.intValue("song_cnt") ?: 0,
                coverUrl = cover?.text("big_url") ?: cover?.text("default_url"),
            )
        }.orEmpty()
    }

    override suspend fun playlistSongs(playlistId: String, limit: Int): List<MusicTrack> {
        val safeLimit = normalizePlaylistSongLimit(limit)
        val url = playlistDetailBaseUrl.newBuilder()
            .addQueryParameter("type", "1")
            .addQueryParameter("json", "1")
            .addQueryParameter("utf8", "1")
            .addQueryParameter("onlysong", "0")
            .addQueryParameter("new_format", "1")
            .addQueryParameter("disstid", playlistId)
            .addQueryParameter("loginUin", "0")
            .addQueryParameter("hostUin", "0")
            .addQueryParameter("format", "json")
            .addQueryParameter("inCharset", "utf8")
            .addQueryParameter("outCharset", "utf-8")
            .addQueryParameter("notice", "0")
            .addQueryParameter("platform", "yqq.json")
            .addQueryParameter("needNewCode", "0")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Referer", "https://y.qq.com/n/yqq/playsquare/$playlistId.html")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "TX", "playlist") as? JsonObject
            ?: throw MusicSourceException("Malformed TX playlist response")
        if (root.intValue("code")?.let { it != 0 } == true) {
            throw MusicSourceException("TX playlist failed: ${root.text("message") ?: "code ${root.text("code")}"}")
        }
        val songs = root.array("cdlist")?.objects()?.firstOrNull()?.array("songlist") ?: return emptyList()
        return songs.objects().take(safeLimit).mapNotNull { raw -> raw.toTxTrack() }.orEmpty()
    }

    private fun JsonObject.toTxTrack(): MusicTrack? {
        val songId = text("mid") ?: return null
        val file = obj("file")
        val mediaMid = file?.text("media_mid") ?: songId
        val album = obj("album")
        val albumId = album?.text("mid").orEmpty()
        val extras = buildMap {
            put("strMediaMid", mediaMid)
            if (albumId.isNotBlank()) put("albumMid", albumId)
            text("id")?.let { put("songId", it) }
        }
        return MusicTrack(
            id = TrackId(id, songId),
            name = decodeSearchEntities(text("title") ?: text("name")),
            artist = singerNames(array("singer")),
            albumName = decodeSearchEntities(album?.text("name")),
            albumId = albumId.takeIf { it.isNotBlank() },
            durationMs = (longValue("interval") ?: 0L).coerceAtLeast(0L) * 1000L,
            coverUrl = if (albumId.isNotBlank()) {
                "https://y.gtimg.cn/music/photo_new/T002R500x500M000$albumId.jpg"
            } else {
                array("singer")?.objects()?.firstOrNull()?.text("mid")
                    ?.takeIf { it.isNotBlank() }
                    ?.let { "https://y.gtimg.cn/music/photo_new/T001R500x500M000$it.jpg" }
            },
            qualities = CHART_QUALITIES,
            extra = extras,
        )
    }

    override suspend fun lyrics(track: MusicTrack): Lyrics {
        val url = lyricsBaseUrl.newBuilder()
            .addQueryParameter("songmid", track.id.value)
            .addQueryParameter("g_tk", "5381")
            .addQueryParameter("loginUin", "0")
            .addQueryParameter("hostUin", "0")
            .addQueryParameter("format", "json")
            .addQueryParameter("inCharset", "utf8")
            .addQueryParameter("outCharset", "utf-8")
            .addQueryParameter("platform", "yqq")
            .addQueryParameter("nobase64", "1")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Referer", "https://y.qq.com/portal/player.html")
            .header("User-Agent", "Mozilla/5.0")
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "TX", "lyrics") as? JsonObject
            ?: throw MusicSourceException("Malformed TX lyrics response")
        val code = root.intValue("code")
        if (code != null && code != 0) {
            throw MusicSourceException("TX lyrics failed: code $code")
        }
        val lyric = root.text("lyric")?.takeIf { it.isNotBlank() } ?: return Lyrics.Empty
        val translation = root.text("trans")?.takeIf { it.isNotBlank() }
        return LrcParser.parse(lyric, translation)
    }

    override suspend fun searchMusic(
        query: String,
        page: Int,
        limit: Int,
    ): SearchPage {
        validateSearchArguments(query, page, limit)
        val payload = buildPayload(query.trim(), page, limit).toString()
        val url = baseUrl.newBuilder()
            .addQueryParameter("sign", TxSearchSigner.sign(payload))
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Referer", "https://y.qq.com/")
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "TX") as? JsonObject
            ?: throw MusicSourceException("Malformed TX search response")
        if (root.intValue("code")?.let { it != 0 } == true) {
            throw MusicSourceException("TX search failed: ${root.text("message") ?: "code ${root.text("code")}"}")
        }
        val service = root.obj("music.search.SearchCgiService")
            ?: root.obj("req")
            ?: throw MusicSourceException("TX search response is missing service result")
        if (service.intValue("code")?.let { it != 0 } == true) {
            throw MusicSourceException(
                "TX search failed: ${service.text("message") ?: "code ${service.text("code")}"}",
            )
        }
        val data = service.obj("data")
            ?: throw MusicSourceException("TX search response is missing data")
        val songs = data.obj("body")?.obj("song")?.array("list")
            ?: throw MusicSourceException("TX search response is missing songs")
        val items = songs.objects().mapNotNull { raw ->
            val songId = raw.text("mid") ?: return@mapNotNull null
            val file = raw.obj("file") ?: return@mapNotNull null
            val mediaMid = file.text("media_mid") ?: return@mapNotNull null
            val album = raw.obj("album")
            val albumId = album?.text("mid").orEmpty()
            val qualitySet = buildSet {
                if ((file.longValue("size_128mp3") ?: 0L) > 0L) add(AudioQuality.STANDARD_128)
                if ((file.longValue("size_320mp3") ?: 0L) > 0L) add(AudioQuality.HIGH_320)
                if ((file.longValue("size_flac") ?: 0L) > 0L) add(AudioQuality.FLAC)
                if ((file.longValue("size_hires") ?: 0L) > 0L) add(AudioQuality.FLAC_24BIT)
            }
            val extras = buildMap {
                put("strMediaMid", mediaMid)
                if (albumId.isNotBlank()) put("albumMid", albumId)
                raw.text("id")?.let { put("songId", it) }
            }
            MusicTrack(
                id = TrackId(id, songId),
                name = decodeSearchEntities(raw.text("title") ?: raw.text("name")),
                artist = singerNames(raw.array("singer")),
                albumName = decodeSearchEntities(album?.text("name")),
                albumId = albumId.takeIf { it.isNotBlank() },
                durationMs = (raw.longValue("interval") ?: 0L).coerceAtLeast(0L) * 1000L,
                coverUrl = coverUrl(albumId, raw),
                qualities = AudioQuality.entries.filter { it in qualitySet },
                extra = extras,
            )
        }
        return SearchPage(
            source = id,
            items = items,
            page = page,
            limit = limit,
            total = data.obj("meta")?.intValue("sum") ?: items.size,
        )
    }

    private fun buildPayload(query: String, page: Int, limit: Int): JsonObject =
        buildJsonObject {
            put(
                "comm",
                buildJsonObject {
                    put("_channelid", "0")
                    put("_os_version", "6.2.9200-2")
                    put("ct", "19")
                    put("cv", "2151")
                    put("guid", "1F70E520B2EAA7D25E11760783C53CA9")
                    put("patch", "118")
                    put("psrf_access_token_expiresAt", 0)
                    put("psrf_qqaccess_token", "")
                    put("psrf_qqopenid", "")
                    put("psrf_qqunionid", "")
                    put("tmeAppID", "qqmusic")
                    put("tmeLoginType", 0)
                    put("uin", "0")
                    put("wid", "7223299733393904640")
                },
            )
            put(
                "music.search.SearchCgiService",
                buildJsonObject {
                    put("module", "music.search.SearchCgiService")
                    put("method", "DoSearchForQQMusicDesktop")
                    put(
                        "param",
                        buildJsonObject {
                            put("grp", 1)
                            put("num_per_page", limit)
                            put("page_num", page)
                            put("query", query)
                            put("remoteplace", "txt.newclient.top")
                            put("search_type", 0)
                            put("searchid", searchId())
                        },
                    )
                },
            )
        }

    private fun searchId(): String =
        UUID.randomUUID().toString().replace("-", "").uppercase(Locale.ROOT) +
            Random.nextInt(100_000).toString().padStart(5, '0')

    private fun coverUrl(albumId: String, raw: JsonObject): String? {
        if (albumId.isNotBlank()) {
            return "https://y.gtimg.cn/music/photo_new/T002R500x500M000$albumId.jpg"
        }
        val singerMid = raw.array("singer")?.objects()?.firstOrNull()?.text("mid")
        return singerMid?.takeIf { it.isNotBlank() }?.let {
            "https://y.gtimg.cn/music/photo_new/T001R500x500M000$it.jpg"
        }
    }

    companion object {
        private val DEFAULT_BASE_URL = "https://u.y.qq.com/cgi-bin/musics.fcg".toHttpUrl()
        private val DEFAULT_HOT_SEARCH_BASE_URL =
            "https://u.y.qq.com/cgi-bin/musicu.fcg".toHttpUrl()
        private val DEFAULT_CHART_BASE_URL = "https://u.y.qq.com/cgi-bin/musicu.fcg".toHttpUrl()
        private val DEFAULT_PLAYLIST_LIST_BASE_URL = "https://u.y.qq.com/cgi-bin/musicu.fcg".toHttpUrl()
        private val DEFAULT_PLAYLIST_DETAIL_BASE_URL =
            "https://c.y.qq.com/qzone/fcg-bin/fcg_ucc_getcdinfo_byids_cp.fcg".toHttpUrl()
        private val DEFAULT_LYRICS_BASE_URL =
            "https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg".toHttpUrl()
        private val CHARTS = listOf(
            MusicChart("26", "热歌榜"),
            MusicChart("27", "新歌榜"),
            MusicChart("62", "飙升榜"),
            MusicChart("4", "流行榜"),
            MusicChart("5", "内地榜"),
            MusicChart("3", "欧美榜"),
        )
        private val JSON_MEDIA_TYPE = "application/json".toMediaType()
        private const val DEFAULT_USER_AGENT = "QQMusic 14090508(android 12)"
    }
}

internal object TxSearchSigner {
    private val PART_1_INDEXES = intArrayOf(23, 14, 6, 36, 16, 7, 19)
    private val PART_2_INDEXES = intArrayOf(16, 1, 32, 12, 19, 27, 8, 5)
    private val SCRAMBLE_VALUES = intArrayOf(
        89, 39, 179, 150, 218, 82, 58, 252, 177, 52,
        186, 123, 120, 64, 242, 133, 143, 161, 121, 179,
    )

    fun sign(payload: String): String {
        val hash = MessageDigest.getInstance("SHA-1")
            .digest(payload.toByteArray(Charsets.UTF_8))
            .joinToString(separator = "") { "%02X".format(it.toInt() and 0xFF) }
        val part1 = PART_1_INDEXES.joinToString(separator = "") { hash[it].toString() }
        val part2 = PART_2_INDEXES.joinToString(separator = "") { hash[it].toString() }
        val part3 = ByteArray(20) { index ->
            (SCRAMBLE_VALUES[index] xor hash.substring(index * 2, index * 2 + 2).toInt(16)).toByte()
        }
        val encoded = ByteString.of(*part3)
            .base64()
            .replace("+", "")
            .replace("/", "")
            .replace("=", "")
        return "zzc$part1$encoded$part2".lowercase(Locale.ROOT)
    }
}
