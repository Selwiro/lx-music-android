package com.selwiro.lxmusic.core.script

data class ScriptDescriptor(
    val id: String,
    val name: String,
    val script: String,
    val description: String = "",
    val version: String = "",
    val author: String = "",
    val homepage: String = "",
)

data class ScriptSourceCapabilities(
    val type: String,
    val actions: List<String>,
    val qualities: List<String>,
)

data class ScriptInitInfo(
    val sources: Map<String, ScriptSourceCapabilities>,
)

class ScriptSourceException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
