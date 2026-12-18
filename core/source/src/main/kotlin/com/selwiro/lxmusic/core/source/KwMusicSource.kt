package com.selwiro.lxmusic.core.source

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.ByteString.Companion.decodeBase64
import java.io.ByteArrayOutputStream
import java.util.zip.Inflater
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class KwMusicSource(
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val baseUrl: HttpUrl = DEFAULT_BASE_URL,
    private val hotSearchBaseUrl: HttpUrl = DEFAULT_HOT_SEARCH_BASE_URL,
    private val chartBaseUrl: HttpUrl = DEFAULT_CHART_BASE_URL,
    private val playlistListBaseUrl: HttpUrl = DEFAULT_PLAYLIST_LIST_BASE_URL,
    private val playlistDetailBaseUrl: HttpUrl = DEFAULT_PLAYLIST_DETAIL_BASE_URL,
    private val lyricsBaseUrl: HttpUrl = DEFAULT_LYRICS_BASE_URL,
) : MusicSource {
    override val id: SourceId = MusicSources.KW

    override suspend fun hotSearch(): List<String> {
        val url = hotSearchBaseUrl.newBuilder()
            .addQueryParameter("prod", "kwplayer_ar_9.3.0.1")
            .addQueryParameter("corp", "kuwo")
            .addQueryParameter("newver", "2")
            .addQueryParameter("vipver", "9.3.0.1")
            .addQueryParameter("source", "kwplayer_ar_9.3.0.1_40.apk")
            .addQueryParameter("p2p", "1")
            .addQueryParameter("notrace", "0")
            .addQueryParameter("uid", "0")
            .addQueryParameter("plat", "kwplayer_ar")
            .addQueryParameter("rformat", "json")
            .addQueryParameter("encoding", "utf8")
            .addQueryParameter("tabid", "1")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Dalvik/2.1.0 (Linux; U; Android 9;)")
            .header("Accept", "application/json")
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "KW") as? JsonObject
            ?: throw MusicSourceException("Malformed KW hot search response")
        if (root.text("status") != "ok") {
            throw MusicSourceException("KW hot search failed: ${root.text("status") ?: "unknown status"}")
        }
        val words = root.array("tagvalue")?.objects()?.mapNotNull { it.text("key") }.orEmpty()
        return words.normalizeHotWords()
    }

    override fun charts(): List<MusicChart> = CHARTS

    override suspend fun chartSongs(chartId: String, limit: Int): List<MusicTrack> {
        val safeLimit = normalizeChartLimit(limit)
        val url = chartBaseUrl.newBuilder()
            .addQueryParameter("from", "pc")
            .addQueryParameter("fmt", "json")
            .addQueryParameter("pn", "0")
            .addQueryParameter("rn", safeLimit.toString())
            .addQueryParameter("type", "bang")
            .addQueryParameter("data", "content")
            .addQueryParameter("id", chartId)
            .addQueryParameter("show_copyright_off", "0")
            .addQueryParameter("pcmp4", "1")
            .addQueryParameter("isbang", "1")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "KW", "chart") as? JsonObject
            ?: throw MusicSourceException("Malformed KW chart response")
        return root.array("musiclist")?.objects()?.take(safeLimit)?.mapNotNull { raw ->
            val songId = raw.text("id") ?: return@mapNotNull null
            MusicTrack(
                id = TrackId(id, songId),
                name = decodeSearchEntities(raw.text("name")),
                artist = formatChartArtist(raw.text("artist")),
                albumName = decodeSearchEntities(raw.text("album")),
                albumId = raw.text("albumid"),
                durationMs = (raw.longValue("song_duration") ?: raw.longValue("duration") ?: 0L)
                    .coerceAtLeast(0L) * 1000L,
                coverUrl = raw.text("pic") ?: raw.text("v9_pic2"),
                qualities = CHART_QUALITIES,
            )
        }.orEmpty()
    }

    override suspend fun recommendedPlaylists(limit: Int): List<MusicPlaylist> {
        val safeLimit = normalizePlaylistLimit(limit)
        val url = playlistListBaseUrl.newBuilder()
            .addQueryParameter("loginUid", "0")
            .addQueryParameter("loginSid", "0")
            .addQueryParameter("appUid", "76039576")
            .addQueryParameter("pn", "1")
            .addQueryParameter("rn", safeLimit.toString())
            .addQueryParameter("order", "hot")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "KW", "playlist") as? JsonObject
            ?: throw MusicSourceException("Malformed KW playlist response")
        val code = root.intValue("code")
        if (code != null && code != 200) {
            throw MusicSourceException("KW playlist failed: code $code")
        }
        return root.obj("data")?.array("data")?.objects()?.take(safeLimit)?.mapNotNull { raw ->
            val id = raw.text("id") ?: return@mapNotNull null
            MusicPlaylist(
                id = id,
                name = decodeSearchEntities(raw.text("name")),
                author = decodeSearchEntities(raw.text("uname")).orEmpty(),
                trackCount = raw.intValue("total") ?: 0,
                coverUrl = raw.text("img"),
            )
        }.orEmpty()
    }

    override suspend fun playlistSongs(playlistId: String, limit: Int): List<MusicTrack> {
        val safeLimit = normalizePlaylistSongLimit(limit)
        val url = playlistDetailBaseUrl.newBuilder()
            .addQueryParameter("op", "getlistinfo")
            .addQueryParameter("pid", playlistId)
            .addQueryParameter("pn", "0")
            .addQueryParameter("rn", safeLimit.toString())
            .addQueryParameter("encode", "utf8")
            .addQueryParameter("keyset", "pl2012")
            .addQueryParameter("identity", "kuwo")
            .addQueryParameter("pcmp4", "1")
            .addQueryParameter("vipver", "MUSIC_9.0.5.0_W1")
            .addQueryParameter("newver", "1")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val root = executeSearchJsonRequest(httpClient, request, "KW", "playlist") as? JsonObject
            ?: throw MusicSourceException("Malformed KW playlist response")
        return root.array("musiclist")?.objects()?.take(safeLimit)?.mapNotNull { raw ->
            val songId = raw.text("id") ?: return@mapNotNull null
            MusicTrack(
                id = TrackId(id, songId),
                name = decodeSearchEntities(raw.text("name")),
                artist = formatChartArtist(raw.text("artist")),
                albumName = decodeSearchEntities(raw.text("album")),
                albumId = raw.text("albumid"),
                durationMs = (raw.longValue("duration") ?: 0L).coerceAtLeast(0L) * 1000L,
                coverUrl = raw.text("musicPic") ?: raw.text("albumpic"),
                qualities = CHART_QUALITIES,
            )
        }.orEmpty()
    }

    override suspend fun lyrics(track: MusicTrack): Lyrics {
        val url = lyricsBaseUrl.newBuilder()
            .addQueryParameter("f", "web")
            .addQueryParameter("type", "lyric")
            .addQueryParameter("lrcx", "0")
            .addQueryParameter("rid", track.id.value)
            .addQueryParameter("encode", "utf8")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "*/*")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()
        val body = executeSearchBinaryRequest(httpClient, request, "KW", "lyrics")
        val text = decodeKwLyrics(body)
        return LrcParser.parse(text)
    }

    private fun decodeKwLyrics(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val header = bytes.copyOfRange(0, minOf(bytes.size, 64))
            .toString(Charsets.ISO_8859_1)
        val separator = header.indexOf("\r\n\r\n")
        val payload = if (separator >= 0) {
            bytes.copyOfRange(separator + 4, bytes.size)
        } else {
            bytes
        }
        return try {
            val inflated = inflate(payload)
            val encoded = inflated.toString(Charsets.UTF_8)
                .filterNot { it.isWhitespace() }
            val encrypted = encoded.decodeBase64()?.toByteArray()
                ?: return inflated.toString(Charsets.UTF_8)
            ByteArray(encrypted.size) { index ->
                (encrypted[index].toInt() xor LYRIC_KEY[index % LYRIC_KEY.size].toInt()).toByte()
            }.toString(Charsets.UTF_8)
        } catch (error: Exception) {
            payload.toString(Charsets.UTF_8)
        }
    }

    private fun inflate(data: ByteArray): ByteArray {
        val inflater = Inflater()
        inflater.setInput(data)
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        try {
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count > 0) {
                    output.write(buffer, 0, count)
                } else if (inflater.needsInput() || inflater.needsDictionary()) {
                    break
                }
            }
        } finally {
            inflater.end()
        }
        return output.toByteArray()
    }

    private fun formatChartArtist(value: String?): String =
        decodeSearchEntities(value)
            .replace("&", "、")
            .replace(Regex("""\s*、\s*"""), "、")

    override suspend fun searchMusic(
        query: String,
        page: Int,
        limit: Int,
    ): SearchPage {
        require(query.isNotBlank()) { "query must not be blank" }
        require(page >= 1) { "page must be >= 1" }
        require(limit in 1..MusicSource.MAX_SEARCH_LIMIT) {
            "limit must be in 1..${MusicSource.MAX_SEARCH_LIMIT}"
        }

        val url = baseUrl.newBuilder()
            .addQueryParameter("client", "kt")
            .addQueryParameter("all", query.trim())
            .addQueryParameter("pn", (page - 1).toString())
            .addQueryParameter("rn", limit.toString())
            .addQueryParameter("uid", "794762570")
            .addQueryParameter("ver", "kwplayer_ar_9.2.2.1")
            .addQueryParameter("vipver", "1")
            .addQueryParameter("show_copyright_off", "1")
            .addQueryParameter("newver", "1")
            .addQueryParameter("ft", "music")
            .addQueryParameter("cluster", "0")
            .addQueryParameter("strategy", "2012")
            .addQueryParameter("encoding", "utf8")
            .addQueryParameter("rformat", "json")
            .addQueryParameter("vermerge", "1")
            .addQueryParameter("mobi", "1")
            .addQueryParameter("issubtitle", "1")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", DEFAULT_USER_AGENT)
            .get()
            .build()

        val response = try {
            httpClient.newCall(request).awaitResponse()
        } catch (error: CancellationException) {
            throw error
        } catch (error: IOException) {
            throw MusicSourceException("KW search request failed", error)
        }

        return withContext(Dispatchers.IO) {
            response.use { httpResponse ->
                if (!httpResponse.isSuccessful) {
                    throw MusicSourceException("KW search returned HTTP ${httpResponse.code}")
                }
                val body = try {
                    httpResponse.body.string()
                } catch (error: IOException) {
                    throw MusicSourceException("Failed to read KW search response", error)
                }
                try {
                    parseSearchPage(body, page, limit)
                } catch (error: MusicSourceException) {
                    throw error
                } catch (error: Exception) {
                    throw MusicSourceException("Malformed KW search response", error)
                }
            }
        }
    }

    private fun parseSearchPage(
        body: String,
        page: Int,
        limit: Int,
    ): SearchPage {
        val root = Json.parseToJsonElement(body).jsonObject
        val rawItems = root["abslist"]?.jsonArray
            ?: throw MusicSourceException("KW search response has no song list")
        val total = root["TOTAL"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
            ?: rawItems.size
        return SearchPage(
            source = MusicSources.KW,
            items = rawItems.map(::parseTrack),
            page = page,
            limit = limit,
            total = total,
        )
    }

    private fun parseTrack(element: JsonElement): MusicTrack {
        val item = element.jsonObject
        val rawId = item.string("MUSICRID")
            ?: throw MusicSourceException("KW search item is missing MUSICRID")
        val name = decodeHtmlEntities(item.string("SONGNAME"))
            ?: throw MusicSourceException("KW search item is missing SONGNAME")
        val artist = decodeHtmlEntities(item.string("ARTIST"))
            .orEmpty()
            .replace(SINGER_SEPARATOR_REGEX, "、")
        val rawDuration = item.string("DURATION")?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val qualityInfo = item.string("N_MINFO") ?: item.string("MINFO")
        return MusicTrack(
            id = TrackId(MusicSources.KW, rawId.removePrefix("MUSIC_")),
            name = name,
            artist = artist,
            albumName = decodeHtmlEntities(item.string("ALBUM")).orEmpty(),
            albumId = decodeHtmlEntities(item.string("ALBUMID")),
            durationMs = rawDuration * 1000L,
            coverUrl = null,
            qualities = parseQualities(qualityInfo),
        )
    }

    private fun parseQualities(rawInfo: String?): List<AudioQuality> {
        if (rawInfo.isNullOrBlank()) return emptyList()
        val found = mutableSetOf<AudioQuality>()
        QUALITY_ENTRY_REGEX.findAll(rawInfo).forEach { match ->
            val bitrate = match.groupValues[2].toIntOrNull()
            when (bitrate) {
                4000 -> found += AudioQuality.FLAC_24BIT
                2000 -> found += AudioQuality.FLAC
                320 -> found += AudioQuality.HIGH_320
                128 -> found += AudioQuality.STANDARD_128
            }
        }
        return AudioQuality.entries.filter { it in found }
    }

    private suspend fun Call.awaitResponse(): Response =
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { cancel() }
            enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (!continuation.isActive) return
                        continuation.resumeWithException(
                            if (call.isCanceled()) CancellationException("KW search cancelled") else e,
                        )
                    }

                    override fun onResponse(call: Call, response: Response) {
                        if (continuation.isActive) {
                            continuation.resume(response)
                        } else {
                            response.close()
                        }
                    }
                },
            )
        }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun decodeHtmlEntities(value: String?): String? {
        if (value == null || !value.contains('&')) return value
        return HTML_ENTITY_REGEX.replace(value) { match ->
            val entity = match.groupValues[1]
            when {
                entity.startsWith("#x", ignoreCase = true) ->
                    entity.substring(2).toIntOrNull(16)?.toCodePointString() ?: match.value

                entity.startsWith("#") ->
                    entity.substring(1).toIntOrNull()?.toCodePointString() ?: match.value

                else -> when (entity) {
                    "amp" -> "&"
                    "lt" -> "<"
                    "gt" -> ">"
                    "quot" -> "\""
                    "apos" -> "'"
                    "nbsp" -> " "
                    else -> match.value
                }
            }
        }
    }

    private fun Int.toCodePointString(): String? {
        if (this !in 0..0x10FFFF || this in 0xD800..0xDFFF) return null
        return String(Character.toChars(this))
    }

    companion object {
        private val DEFAULT_BASE_URL = "https://search.kuwo.cn/r.s".toHttpUrl()
        private val DEFAULT_HOT_SEARCH_BASE_URL = "https://hotword.kuwo.cn/hotword.s".toHttpUrl()
        private val DEFAULT_CHART_BASE_URL = "https://kbangserver.kuwo.cn/ksong.s".toHttpUrl()
        private val DEFAULT_PLAYLIST_LIST_BASE_URL =
            "https://wapi.kuwo.cn/api/pc/classify/playlist/getRcmPlayList".toHttpUrl()
        private val DEFAULT_PLAYLIST_DETAIL_BASE_URL = "https://nplserver.kuwo.cn/pl.svc".toHttpUrl()
        private val DEFAULT_LYRICS_BASE_URL = "https://mlyric.kuwo.cn/mobi.s".toHttpUrl()
        private val LYRIC_KEY = "yeelion".toByteArray(Charsets.UTF_8)
        private val CHARTS = listOf(
            MusicChart("93", "飙升榜"),
            MusicChart("16", "热歌榜"),
            MusicChart("17", "新歌榜"),
            MusicChart("104", "华语榜"),
            MusicChart("22", "欧美榜"),
            MusicChart("182", "粤语榜"),
        )
        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; WOW64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/69.0.3497.100 Safari/537.36"
        private val QUALITY_ENTRY_REGEX =
            Regex("""level:(\w+),bitrate:(\d+),format:(\w+),size:([\w.]+)""")
        private val SINGER_SEPARATOR_REGEX = Regex("""\s*&\s*""")
        private val HTML_ENTITY_REGEX = Regex("""&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);""")
        fun defaultHttpClient(): OkHttpClient =
            OkHttpClient.Builder()
                .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
                .writeTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
                .build()
    }
}
