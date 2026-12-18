package com.selwiro.lxmusic.core.script

import android.content.Context
import android.util.Log
import com.whl.quickjs.android.QuickJSLoader
import com.whl.quickjs.wrapper.JSCallFunction
import com.whl.quickjs.wrapper.JSObject
import com.whl.quickjs.wrapper.QuickJSContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.Closeable
import java.io.IOException
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Runs one legacy LX Music custom source script in an embedded QuickJS runtime.
 *
 * All JavaScript execution and all QuickJSContext access happen on one dedicated
 * thread. Network callbacks and timers post back to that thread before touching
 * the context. Callers may invoke the public blocking methods from any other
 * thread; they must not be called from inside a script callback.
 */
class LegacyScriptSource private constructor(
    private val appContext: Context,
    private val descriptor: ScriptDescriptor,
    private val httpClient: OkHttpClient,
) : Closeable {
    private val bridgeKey: String = UUID.randomUUID().toString()
    private val jsExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "lx-script-js").apply { isDaemon = true }
    }
    private val timerExecutor: ScheduledExecutorService =
        Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "lx-script-timer").apply { isDaemon = true }
        }
    private val pendingSourceRequests = ConcurrentHashMap<String, PendingResult<JsonElement>>()
    private val pendingHttpCalls = ConcurrentHashMap<String, Call>()
    private val closed = AtomicBoolean(false)
    private val initResult = PendingResult<ScriptInitInfo>()
    private val preloadScript: String by lazy {
        appContext.assets.open(PRELOAD_ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    @Volatile
    private var jsContext: QuickJSContext? = null

    @Volatile
    private var scriptInitInfo: ScriptInitInfo? = null

    val initInfo: ScriptInitInfo
        get() = scriptInitInfo ?: throw ScriptSourceException("Script is not initialized")

    init {
        jsExecutor.execute { loadScript() }
    }

    /**
     * Calls the script's registered `musicUrl` action and waits for its result.
     */
    fun resolveMusicUrl(
        source: String,
        quality: String,
        musicInfo: JsonObject,
        timeoutMs: Long = DEFAULT_SOURCE_REQUEST_TIMEOUT_MS,
    ): String {
        if (closed.get()) throw ScriptSourceException("Script source is closed")
        val capabilities = initInfo.sources[source]
            ?: throw ScriptSourceException("Script does not expose source '$source'")
        if (ACTION_MUSIC_URL !in capabilities.actions) {
            throw ScriptSourceException("Script does not expose the musicUrl action for '$source'")
        }
        if (quality !in capabilities.qualities) {
            throw ScriptSourceException("Script does not support quality '$quality' for '$source'")
        }

        val requestKey = "request__${UUID.randomUUID()}"
        val pending = PendingResult<JsonElement>()
        pendingSourceRequests[requestKey] = pending
        val requestPayload = buildJsonObject {
            put("requestKey", requestKey)
            put(
                "data",
                buildJsonObject {
                    put("source", source)
                    put("action", ACTION_MUSIC_URL)
                    put(
                        "info",
                        buildJsonObject {
                            put("type", quality)
                            put("musicInfo", musicInfo)
                        },
                    )
                },
            )
        }

        jsExecutor.execute {
            if (closed.get()) {
                pending.fail(ScriptSourceException("Script source is closed"))
                return@execute
            }
            try {
                callJsNative("request", requestPayload.toString())
            } catch (error: Throwable) {
                pending.fail(ScriptSourceException("Failed to invoke script request handler", error))
            }
        }

        return try {
            val result = pending.await(timeoutMs)
            val data = result.jsonObject["data"]?.jsonObject
            val url = data?.get("url")?.jsonPrimitive?.contentOrNull
                ?: throw ScriptSourceException("Script returned no music URL")
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                throw ScriptSourceException("Script returned an unsupported URL")
            }
            url
        } finally {
            pendingSourceRequests.remove(requestKey)
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        pendingSourceRequests.values.forEach { it.fail(ScriptSourceException("Script source is closed")) }
        pendingSourceRequests.clear()
        pendingHttpCalls.values.forEach { it.cancel() }
        pendingHttpCalls.clear()
        initResult.fail(ScriptSourceException("Script source is closed"))
        timerExecutor.shutdownNow()
        jsExecutor.execute {
            runCatching { jsContext?.destroy() }
                .onFailure { Log.w(TAG, "Failed to destroy QuickJS context", it) }
            jsContext = null
        }
        jsExecutor.shutdown()
    }

    private fun loadScript() {
        try {
            ensureQuickJsLoader()
            val preload = preloadScript
            val context = QuickJSContext.create()
            jsContext = context
            context.setConsole(
                object : QuickJSContext.Console {
                    override fun log(message: String) {
                        Log.d(TAG, "[${descriptor.id}] $message")
                    }

                    override fun info(message: String) {
                        Log.i(TAG, "[${descriptor.id}] $message")
                    }

                    override fun warn(message: String) {
                        Log.w(TAG, "[${descriptor.id}] $message")
                    }

                    override fun error(message: String) {
                        Log.e(TAG, "[${descriptor.id}] $message")
                    }
                },
            )
            context.setMemoryLimit(MAX_SCRIPT_MEMORY_BYTES)
            context.setMaxStackSize(MAX_SCRIPT_STACK_BYTES)
            context.setEnableStackTrace(true)

            val global = context.getGlobalObject()
            registerBridge(global)
            context.evaluate(preload)
            global.getJSFunction("lx_setup").call(
                bridgeKey,
                descriptor.id,
                descriptor.name,
                descriptor.description,
                descriptor.version,
                descriptor.author,
                descriptor.homepage,
                descriptor.script,
            )
            context.evaluate(descriptor.script)
        } catch (error: Throwable) {
            Log.e(TAG, "Failed to load script '${descriptor.id}'", error)
            initResult.fail(ScriptSourceException("Failed to load custom source script", error))
            pendingSourceRequests.values.forEach {
                it.fail(ScriptSourceException("Script failed while loading", error))
            }
        }
    }

    private fun registerBridge(global: JSObject) {
        global.setProperty(
            "__lx_native_call__",
            object : JSCallFunction {
                override fun call(vararg args: Any?): Any? = handleNativeCall(args)
            },
        )
        global.setProperty(
            "__lx_native_call__set_timeout",
            object : JSCallFunction {
                override fun call(vararg args: Any?): Any? {
                    val id = (args.getOrNull(0) as? Number)?.toLong() ?: return null
                    val delayMs = ((args.getOrNull(1) as? Number)?.toLong() ?: 0L)
                        .coerceIn(0L, MAX_TIMER_DELAY_MS)
                    timerExecutor.schedule(
                        {
                            jsExecutor.execute {
                                if (!closed.get()) {
                                    runCatching { callJsNativeRaw("__set_timeout__", id) }
                                        .onFailure { Log.w(TAG, "Timer dispatch failed", it) }
                                }
                            }
                        },
                        delayMs,
                        TimeUnit.MILLISECONDS,
                    )
                    return null
                }
            },
        )
        global.setProperty(
            "__lx_native_call__utils_str2b64",
            object : JSCallFunction {
                override fun call(vararg args: Any?): Any? =
                    (args.getOrNull(0) as? String)?.let(ScriptCrypto::encodeUtf8ToBase64) ?: ""
            },
        )
        global.setProperty(
            "__lx_native_call__utils_b642buf",
            object : JSCallFunction {
                override fun call(vararg args: Any?): Any? =
                    (args.getOrNull(0) as? String)?.let(ScriptCrypto::decodeBase64ToJsonByteArray) ?: ""
            },
        )
        global.setProperty(
            "__lx_native_call__utils_str2md5",
            object : JSCallFunction {
                override fun call(vararg args: Any?): Any? =
                    (args.getOrNull(0) as? String)?.let(ScriptCrypto::md5) ?: ""
            },
        )
        global.setProperty(
            "__lx_native_call__utils_aes_encrypt",
            object : JSCallFunction {
                override fun call(vararg args: Any?): Any? {
                    val data = args.getOrNull(0) as? String ?: return ""
                    val key = args.getOrNull(1) as? String ?: return ""
                    val iv = args.getOrNull(2) as? String ?: return ""
                    val transformation = args.getOrNull(3) as? String ?: return ""
                    return ScriptCrypto.aesEncrypt(data, key, iv, transformation)
                }
            },
        )
        global.setProperty(
            "__lx_native_call__utils_rsa_encrypt",
            object : JSCallFunction {
                override fun call(vararg args: Any?): Any? {
                    val data = args.getOrNull(0) as? String ?: return ""
                    val key = args.getOrNull(1) as? String ?: return ""
                    val padding = args.getOrNull(2) as? String ?: return ""
                    return ScriptCrypto.rsaEncrypt(data, key, padding)
                }
            },
        )
    }

    private fun handleNativeCall(args: Array<out Any?>): Any? {
        if (args.getOrNull(0) as? String != bridgeKey) return null
        val action = args.getOrNull(1) as? String ?: return null
        val data = args.getOrNull(2) as? String
        when (action) {
            "init" -> handleInit(data)
            "request" -> handleHttpRequest(data)
            "cancelRequest" -> handleCancelRequest(data)
            "response" -> handleSourceResponse(data)
            "showUpdateAlert" -> Log.i(TAG, "[${descriptor.id}] Script requested an update alert")
            "log" -> Log.d(TAG, "[${descriptor.id}] ${data.orEmpty()}")
            else -> Log.w(TAG, "Unknown native action from script: $action")
        }
        return null
    }

    private fun handleInit(data: String?) {
        val payload = parseJsonObject(data)
        if (payload == null) {
            initResult.fail(ScriptSourceException("Invalid script init payload"))
            return
        }
        val status = payload["status"]?.jsonPrimitive?.booleanOrNull == true
        if (!status) {
            val message = payload["errorMessage"]?.jsonPrimitive?.contentOrNull ?: "Init failed"
            initResult.fail(ScriptSourceException("Script init failed: $message"))
            return
        }
        val sources = payload["info"]?.jsonObject?.get("sources")?.jsonObject
            ?: JsonObject(emptyMap())
        val capabilities = sources.mapValues { (_, value) ->
            val source = value.jsonObject
            ScriptSourceCapabilities(
                type = source["type"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                actions = source.stringList("actions"),
                qualities = source.stringList("qualitys"),
            )
        }
        val info = ScriptInitInfo(sources = capabilities)
        scriptInitInfo = info
        initResult.succeed(info)
    }

    private fun handleHttpRequest(data: String?) {
        val payload = parseJsonObject(data)
        if (payload == null) {
            Log.w(TAG, "Ignoring malformed HTTP request from script")
            return
        }
        val requestKey = payload["requestKey"]?.jsonPrimitive?.contentOrNull
        val url = payload["url"]?.jsonPrimitive?.contentOrNull
        if (requestKey == null || url == null) {
            Log.w(TAG, "Ignoring HTTP request without requestKey or url")
            return
        }
        val options = payload["options"]?.jsonObject ?: JsonObject(emptyMap())
        try {
            val request = buildHttpRequest(url, options)
            val call = httpClient.newCall(request)
            val timeoutMs = options["timeout"]?.jsonPrimitive?.longOrNull
                ?.coerceIn(MIN_HTTP_TIMEOUT_MS, MAX_HTTP_TIMEOUT_MS)
                ?: DEFAULT_HTTP_TIMEOUT_MS
            call.timeout().timeout(timeoutMs, TimeUnit.MILLISECONDS)
            pendingHttpCalls[requestKey] = call
            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        pendingHttpCalls.remove(requestKey)
                        deliverHttpError(requestKey, e.message ?: "HTTP request failed")
                    }

                    override fun onResponse(call: Call, response: Response) {
                        pendingHttpCalls.remove(requestKey)
                        val result = runCatching {
                            response.use { buildHttpResponsePayload(requestKey, it) }
                        }
                        result.onSuccess { deliverHttpPayload(requestKey, it) }
                            .onFailure { error ->
                                deliverHttpError(requestKey, error.message ?: "Failed to read HTTP response")
                            }
                    }
                },
            )
        } catch (error: Throwable) {
            deliverHttpError(requestKey, error.message ?: "Invalid HTTP request")
        }
    }

    private fun handleCancelRequest(data: String?) {
        val requestKey = runCatching {
            Json.parseToJsonElement(data ?: return).jsonPrimitive.contentOrNull
        }.getOrNull() ?: return
        pendingHttpCalls.remove(requestKey)?.cancel()
    }

    private fun handleSourceResponse(data: String?) {
        val payload = parseJsonObject(data) ?: return
        val requestKey = payload["requestKey"]?.jsonPrimitive?.contentOrNull ?: return
        val pending = pendingSourceRequests.remove(requestKey) ?: return
        val status = payload["status"]?.jsonPrimitive?.booleanOrNull == true
        if (!status) {
            val message = payload["errorMessage"]?.jsonPrimitive?.contentOrNull ?: "Script request failed"
            pending.fail(ScriptSourceException(message))
        } else {
            val result = payload["result"] ?: JsonNull
            pending.succeed(result)
        }
    }

    private fun buildHttpRequest(url: String, options: JsonObject): Request {
        val method = (options["method"]?.jsonPrimitive?.contentOrNull ?: "GET").uppercase(Locale.ROOT)
        val headers = options["headers"]?.jsonObject ?: JsonObject(emptyMap())
        val customContentType = headers["Content-Type"]?.jsonPrimitive?.contentOrNull
            ?: headers["content-type"]?.jsonPrimitive?.contentOrNull
        val body = buildRequestBody(options, method, customContentType)

        val builder = Request.Builder().url(url)
        headers.forEach { (name, value) ->
            if (!name.equals("Content-Type", ignoreCase = true) &&
                !name.equals("Content-Length", ignoreCase = true) &&
                !name.equals("Host", ignoreCase = true)
            ) {
                builder.header(name, value.jsonPrimitive.contentOrNull ?: value.toString())
            }
        }
        if (headers["Accept"] == null && headers["accept"] == null) {
            builder.header("Accept", "application/json")
        }
        if (headers["User-Agent"] == null && headers["user-agent"] == null) {
            builder.header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36",
            )
        }
        builder.method(method, body)
        return builder.build()
    }

    private fun buildRequestBody(
        options: JsonObject,
        method: String,
        customContentType: String?,
    ): RequestBody? {
        val form = options["form"] as? JsonObject
        if (form != null) {
            if (method == "GET" || method == "HEAD") {
                throw IllegalArgumentException("Form body is not allowed for $method requests")
            }
            val formBody = FormBody.Builder()
            form.forEach { (key, value) ->
                formBody.add(key, value.jsonPrimitive.contentOrNull ?: value.toString())
            }
            return formBody.build()
        }

        if (options["formData"] != null) {
            throw IllegalArgumentException("formData is not supported yet")
        }

        val body = options["body"] ?: return if (method == "POST" || method == "PUT" || method == "PATCH") {
            ByteArray(0).toRequestBody(null)
        } else {
            null
        }
        if (method == "GET" || method == "HEAD") {
            throw IllegalArgumentException("Request body is not allowed for $method requests")
        }
        val mediaType = (customContentType ?: if (body is JsonPrimitive) "text/plain; charset=utf-8" else "application/json")
            .toMediaTypeOrNull()
        val text = if (body is JsonPrimitive) body.content else body.toString()
        return text.toRequestBody(mediaType)
    }

    private fun buildHttpResponsePayload(
        requestKey: String,
        response: Response,
    ): String {
        val bodyText = response.body.string()
        val parsedBody = runCatching { Json.parseToJsonElement(bodyText) }.getOrElse { JsonPrimitive(bodyText) }
        val responseHeaders = buildJsonObject {
            response.headers.forEach { (name, value) ->
                put(name.lowercase(Locale.ROOT), JsonPrimitive(value))
            }
        }
        val responseBody = buildJsonObject {
            put("statusCode", response.code)
            put("statusMessage", response.message)
            put("headers", responseHeaders)
            put("body", parsedBody)
        }
        return buildJsonObject {
            put("requestKey", requestKey)
            put("error", JsonNull)
            put("response", responseBody)
        }.toString()
    }

    private fun deliverHttpError(requestKey: String, message: String) {
        deliverHttpPayload(
            requestKey,
            buildJsonObject {
                put("requestKey", requestKey)
                put("error", message)
                put("response", JsonNull)
            }.toString(),
        )
    }

    private fun deliverHttpPayload(requestKey: String, payload: String) {
        if (closed.get()) return
        jsExecutor.execute {
            if (closed.get()) return@execute
            try {
                callJsNative("response", payload)
            } catch (error: Throwable) {
                Log.w(TAG, "Failed to deliver HTTP response for $requestKey", error)
            }
        }
    }

    private fun callJsNative(action: String, data: String) {
        val context = jsContext ?: throw ScriptSourceException("QuickJS context is not available")
        context.getGlobalObject()
            .getJSFunction("__lx_native__")
            .call(bridgeKey, action, data)
    }

    private fun callJsNativeRaw(action: String, argument: Any?) {
        val context = jsContext ?: throw ScriptSourceException("QuickJS context is not available")
        context.getGlobalObject()
            .getJSFunction("__lx_native__")
            .call(bridgeKey, action, argument)
    }

    private fun parseJsonObject(data: String?): JsonObject? {
        if (data == null) return null
        return runCatching { Json.parseToJsonElement(data).jsonObject }.getOrNull()
    }

    private fun JsonObject.stringList(key: String): List<String> =
        this[key]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()

    private fun ensureQuickJsLoader() {
        QuickJSLoader.init()
    }

    private class PendingResult<T> {
        private val latch = CountDownLatch(1)

        @Volatile
        private var value: T? = null

        @Volatile
        private var failure: Throwable? = null

        fun succeed(result: T) {
            value = result
            latch.countDown()
        }

        fun fail(error: Throwable) {
            failure = error
            latch.countDown()
        }

        fun await(timeoutMs: Long): T {
            if (!latch.await(timeoutMs, TimeUnit.MILLISECONDS)) {
                throw ScriptSourceException("Timed out after ${timeoutMs}ms")
            }
            failure?.let { throw it }
            @Suppress("UNCHECKED_CAST")
            return value as T
        }
    }

    companion object {
        private const val TAG = "LegacyScriptSource"
        private const val PRELOAD_ASSET = "lx-script/user-api-preload.js"
        private const val ACTION_MUSIC_URL = "musicUrl"
        private const val DEFAULT_HTTP_TIMEOUT_MS = 13_000L
        private const val MIN_HTTP_TIMEOUT_MS = 1_000L
        private const val MAX_HTTP_TIMEOUT_MS = 60_000L
        private const val DEFAULT_SOURCE_REQUEST_TIMEOUT_MS = 20_000L
        private const val MAX_TIMER_DELAY_MS = 600_000L
        private const val MAX_SCRIPT_MEMORY_BYTES = 64 * 1024 * 1024
        private const val MAX_SCRIPT_STACK_BYTES = 1024 * 1024

        fun open(
            context: Context,
            descriptor: ScriptDescriptor,
            httpClient: OkHttpClient = defaultHttpClient(),
            initTimeoutMs: Long = 10_000L,
        ): LegacyScriptSource {
            val source = LegacyScriptSource(context.applicationContext, descriptor, httpClient)
            return try {
                source.initResult.await(initTimeoutMs)
                source
            } catch (error: Throwable) {
                source.close()
                throw when (error) {
                    is ScriptSourceException -> error
                    else -> ScriptSourceException("Timed out while initializing script", error)
                }
            }
        }

        fun defaultHttpClient(): OkHttpClient =
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(13, TimeUnit.SECONDS)
                .writeTimeout(13, TimeUnit.SECONDS)
                .build()
    }
}
