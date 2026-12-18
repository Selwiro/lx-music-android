package com.selwiro.lxmusic.data.source

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.util.UUID

interface CustomSourceStore {
    suspend fun list(): List<CustomSourceInfo>
    suspend fun getActiveId(): String?
    suspend fun getScript(id: String): String?
    suspend fun importScript(script: String): CustomSourceInfo
    suspend fun setActive(id: String?)
    suspend fun remove(id: String)

    companion object {
        const val MAX_SCRIPT_BYTES = 1_048_576
    }
}

@Serializable
private data class CustomSourceIndex(
    val activeId: String? = null,
    val sources: List<CustomSourceInfo> = emptyList(),
)

class FileCustomSourceStore(
    private val directory: File,
    private val json: Json = JSON,
) : CustomSourceStore {
    private val mutex = Mutex()
    private val indexFile: File get() = File(directory, "index.json")

    override suspend fun list(): List<CustomSourceInfo> = withContext(Dispatchers.IO) {
        mutex.withLock { readIndex().sources }
    }

    override suspend fun getActiveId(): String? = withContext(Dispatchers.IO) {
        mutex.withLock { readIndex().activeId }
    }

    override suspend fun getScript(id: String): String? = withContext(Dispatchers.IO) {
        mutex.withLock { readScriptFile(id) }
    }

    override suspend fun importScript(script: String): CustomSourceInfo = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (script.toByteArray(Charsets.UTF_8).size > CustomSourceStore.MAX_SCRIPT_BYTES) {
                throw CustomSourceException(
                    "Script is too large (max ${CustomSourceStore.MAX_SCRIPT_BYTES} bytes)",
                )
            }
            val metadata = CustomSourceScriptParser.parse(script)
            directory.mkdirs()
            if (!directory.isDirectory) {
                throw CustomSourceException("Cannot create custom source directory")
            }
            val now = System.currentTimeMillis()
            val id = "user_api_${UUID.randomUUID().toString().take(8)}_$now"
            val info = CustomSourceInfo(
                id = id,
                name = metadata.name,
                description = metadata.description,
                version = metadata.version,
                author = metadata.author,
                homepage = metadata.homepage,
            )
            val scriptFile = File(directory, "$id.js")
            try {
                scriptFile.writeText(script, Charsets.UTF_8)
                val index = readIndex()
                writeIndex(index.copy(sources = index.sources + info))
            } catch (error: Exception) {
                scriptFile.delete()
                throw CustomSourceException("Failed to save custom source", error)
            }
            info
        }
    }

    override suspend fun setActive(id: String?) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val index = readIndex()
            if (id != null) {
                if (index.sources.none { it.id == id } || !scriptFile(id).isFile) {
                    throw CustomSourceException("Custom source not found: $id")
                }
            }
            writeIndex(index.copy(activeId = id))
        }
    }

    override suspend fun remove(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val index = readIndex()
            if (index.sources.none { it.id == id }) return@withLock
            writeIndex(
                index.copy(
                    sources = index.sources.filterNot { it.id == id },
                    activeId = index.activeId.takeUnless { it == id },
                ),
            )
            scriptFile(id).delete()
        }
    }

    private fun readIndex(): CustomSourceIndex {
        if (!indexFile.isFile) return CustomSourceIndex()
        return try {
            json.decodeFromString(CustomSourceIndex.serializer(), indexFile.readText(Charsets.UTF_8))
        } catch (error: Exception) {
            throw CustomSourceException("Failed to read custom source index", error)
        }
    }

    private fun writeIndex(index: CustomSourceIndex) {
        directory.mkdirs()
        val temp = File(directory, "index-${UUID.randomUUID()}.tmp")
        temp.writeText(
            json.encodeToString(CustomSourceIndex.serializer(), index),
            Charsets.UTF_8,
        )
        if (!temp.renameTo(indexFile)) {
            indexFile.delete()
            if (!temp.renameTo(indexFile)) {
                temp.delete()
                throw CustomSourceException("Failed to replace custom source index")
            }
        }
    }

    private fun readScriptFile(id: String): String? {
        if (!isValidId(id)) return null
        val file = scriptFile(id)
        return if (file.isFile) file.readText(Charsets.UTF_8) else null
    }

    private fun scriptFile(id: String): File = File(directory, "$id.js")

    private fun isValidId(id: String): Boolean = id.matches(Regex("""[A-Za-z0-9_-]+"""))

    companion object {
        private val JSON = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}
