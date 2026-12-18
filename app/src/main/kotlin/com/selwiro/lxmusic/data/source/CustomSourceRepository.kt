package com.selwiro.lxmusic.data.source

import android.content.Context
import com.selwiro.lxmusic.core.script.LegacyScriptSource
import com.selwiro.lxmusic.core.script.ScriptDescriptor
import com.selwiro.lxmusic.core.script.ScriptInitInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CustomSourceRepository @Inject constructor(
    private val store: CustomSourceStore,
    @ApplicationContext context: Context,
) {
    private val appContext = context.applicationContext
    private val mutex = Mutex()
    private var runtime: LegacyScriptSource? = null
    private var loadedSourceId: String? = null
    private var loadedCapabilities: ScriptInitInfo? = null

    suspend fun list(): List<CustomSourceInfo> = store.list()

    suspend fun getActiveId(): String? = store.getActiveId()

    suspend fun importScript(script: String): CustomSourceInfo = store.importScript(script)

    suspend fun remove(id: String) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (loadedSourceId == id) closeRuntimeLocked()
                store.remove(id)
            }
        }
    }

    suspend fun setActive(id: String): ActiveSourceState = withContext(Dispatchers.IO) {
        mutex.withLock {
            store.setActive(id)
            closeRuntimeLocked()
            loadActiveLocked()
        }
    }

    suspend fun clearActive(): ActiveSourceState = withContext(Dispatchers.IO) {
        mutex.withLock {
            store.setActive(null)
            closeRuntimeLocked()
            ActiveSourceState()
        }
    }

    suspend fun activeState(refresh: Boolean = false): ActiveSourceState = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (refresh) closeRuntimeLocked()
            loadActiveLocked()
        }
    }

    suspend fun resolveMusicUrl(
        source: String,
        quality: String,
        musicInfo: JsonObject,
    ): String = withContext(Dispatchers.IO) {
        mutex.withLock {
            val activeRuntime = ensureRuntimeLocked()
            activeRuntime.resolveMusicUrl(source, quality, musicInfo)
        }
    }

    private suspend fun loadActiveLocked(): ActiveSourceState {
        val activeId = store.getActiveId()
        if (activeId == null) {
            closeRuntimeLocked()
            return ActiveSourceState()
        }
        if (runtime != null && loadedSourceId == activeId) {
            val info = store.list().firstOrNull { it.id == activeId }
            return ActiveSourceState(info = info, capabilities = loadedCapabilities)
        }

        closeRuntimeLocked()
        val info = store.list().firstOrNull { it.id == activeId }
        if (info == null) {
            store.setActive(null)
            return ActiveSourceState(errorMessage = "Active custom source was not found")
        }
        val script = store.getScript(activeId)
        if (script == null) {
            return ActiveSourceState(info = info, errorMessage = "Custom source script file is missing")
        }

        return try {
            val opened = LegacyScriptSource.open(
                context = appContext,
                descriptor = ScriptDescriptor(
                    id = info.id,
                    name = info.name,
                    description = info.description,
                    version = info.version,
                    author = info.author,
                    homepage = info.homepage,
                    script = script,
                ),
            )
            runtime = opened
            loadedSourceId = activeId
            loadedCapabilities = opened.initInfo
            ActiveSourceState(info = info, capabilities = opened.initInfo)
        } catch (error: Exception) {
            ActiveSourceState(
                info = info,
                errorMessage = "Failed to load custom source: ${error.message ?: "unknown error"}",
            )
        }
    }

    private suspend fun ensureRuntimeLocked(): LegacyScriptSource {
        runtime?.let { return it }
        val state = loadActiveLocked()
        if (state.capabilities == null) {
            throw CustomSourceException(state.errorMessage ?: "No active custom source")
        }
        return runtime
            ?: throw CustomSourceException(state.errorMessage ?: "No active custom source")
    }

    private fun closeRuntimeLocked() {
        runtime?.close()
        runtime = null
        loadedSourceId = null
        loadedCapabilities = null
    }
}
