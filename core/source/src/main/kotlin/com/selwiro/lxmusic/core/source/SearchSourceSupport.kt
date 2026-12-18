package com.selwiro.lxmusic.core.source

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private val HTML_ENTITY_REGEX = Regex("""&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);""")
internal val CHART_QUALITIES = listOf(
    AudioQuality.FLAC_24BIT,
    AudioQuality.FLAC,
    AudioQuality.HIGH_320,
    AudioQuality.STANDARD_128,
)

internal fun validateSearchArguments(query: String, page: Int, limit: Int) {
    require(query.isNotBlank()) { "query must not be blank" }
    require(page >= 1) { "page must be >= 1" }
    require(limit in 1..MusicSource.MAX_SEARCH_LIMIT) {
        "limit must be in 1..${MusicSource.MAX_SEARCH_LIMIT}"
    }
}

internal fun normalizeChartLimit(limit: Int): Int =
    limit.coerceIn(1, MusicSource.MAX_CHART_LIMIT)

internal fun normalizePlaylistLimit(limit: Int): Int =
    limit.coerceIn(1, MusicSource.MAX_PLAYLIST_LIMIT)

internal fun normalizePlaylistSongLimit(limit: Int): Int =
    limit.coerceIn(1, MusicSource.MAX_PLAYLIST_SONG_LIMIT)

internal fun defaultSearchHttpClient(): OkHttpClient =
    OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

internal suspend fun executeSearchJsonRequest(
    httpClient: OkHttpClient,
    request: Request,
    sourceName: String,
    requestType: String = "search",
): JsonElement {
    val response = try {
        httpClient.newCall(request).awaitSearchResponse()
    } catch (error: CancellationException) {
        throw error
    } catch (error: IOException) {
        throw MusicSourceException("$sourceName $requestType request failed", error)
    }
    return withContext(Dispatchers.IO) {
        response.use { httpResponse ->
            if (!httpResponse.isSuccessful) {
                throw MusicSourceException("$sourceName $requestType returned HTTP ${httpResponse.code}")
            }
            val body = try {
                httpResponse.body.string()
            } catch (error: IOException) {
                throw MusicSourceException("Failed to read $sourceName $requestType response", error)
            }
            try {
                Json.parseToJsonElement(body)
            } catch (error: Exception) {
                throw MusicSourceException("Malformed $sourceName $requestType response", error)
            }
        }
    }
}

internal suspend fun executeSearchTextRequest(
    httpClient: OkHttpClient,
    request: Request,
    sourceName: String,
    requestType: String = "lyrics",
): String = String(
    executeSearchBinaryRequest(httpClient, request, sourceName, requestType),
    Charsets.UTF_8,
)

internal suspend fun executeSearchBinaryRequest(
    httpClient: OkHttpClient,
    request: Request,
    sourceName: String,
    requestType: String = "lyrics",
): ByteArray {
    val response = try {
        httpClient.newCall(request).awaitSearchResponse()
    } catch (error: CancellationException) {
        throw error
    } catch (error: IOException) {
        throw MusicSourceException("$sourceName $requestType request failed", error)
    }
    return withContext(Dispatchers.IO) {
        response.use { httpResponse ->
            if (!httpResponse.isSuccessful) {
                throw MusicSourceException("$sourceName $requestType returned HTTP ${httpResponse.code}")
            }
            try {
                httpResponse.body.bytes()
            } catch (error: IOException) {
                throw MusicSourceException("Failed to read $sourceName $requestType response", error)
            }
        }
    }
}

private suspend fun Call.awaitSearchResponse(): Response =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (!continuation.isActive) return
                    continuation.resumeWithException(
                        if (call.isCanceled()) {
                            CancellationException("Search request cancelled")
                        } else {
                            e
                        },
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

internal fun JsonObject.text(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull

internal fun JsonObject.longValue(key: String): Long? =
    text(key)?.toLongOrNull() ?: text(key)?.toDoubleOrNull()?.toLong()

internal fun JsonObject.intValue(key: String): Int? = longValue(key)?.toInt()

internal fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

internal fun JsonObject.array(key: String): JsonArray? = this[key] as? JsonArray

internal fun JsonArray.objects(): List<JsonObject> = mapNotNull { it as? JsonObject }

internal fun JsonElement?.textOrNull(): String? =
    (this as? JsonPrimitive)?.contentOrNull

internal fun singerNames(array: JsonArray?): String =
    array?.mapNotNull { element ->
        when (element) {
            is JsonObject -> element.text("name")
            is JsonPrimitive -> element.contentOrNull
            else -> null
        }
    }?.filter { it.isNotBlank() }?.joinToString(separator = "、").orEmpty()

internal fun Iterable<String?>.normalizeHotWords(
    limit: Int = MusicSource.DEFAULT_HOT_SEARCH_LIMIT,
): List<String> =
    mapNotNull { it }
        .map { decodeSearchEntities(it).trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .take(limit)

internal fun decodeSearchEntities(value: String?): String {
    if (value == null || !value.contains('&')) return value.orEmpty()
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
