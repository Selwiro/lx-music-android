package com.selwiro.lxmusic.data.source

import com.selwiro.lxmusic.core.script.ScriptInitInfo
import kotlinx.serialization.Serializable

@Serializable
data class CustomSourceInfo(
    val id: String,
    val name: String = "",
    val description: String = "",
    val version: String = "",
    val author: String = "",
    val homepage: String = "",
)

data class CustomSourceMetadata(
    val name: String = "",
    val description: String = "",
    val version: String = "",
    val author: String = "",
    val homepage: String = "",
)

data class ActiveSourceState(
    val info: CustomSourceInfo? = null,
    val capabilities: ScriptInitInfo? = null,
    val errorMessage: String? = null,
)

class CustomSourceException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
