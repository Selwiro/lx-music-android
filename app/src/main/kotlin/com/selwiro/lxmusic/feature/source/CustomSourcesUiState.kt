package com.selwiro.lxmusic.feature.source

import com.selwiro.lxmusic.core.script.ScriptInitInfo
import com.selwiro.lxmusic.data.source.CustomSourceInfo

data class CustomSourcesUiState(
    val isLoading: Boolean = true,
    val isWorking: Boolean = false,
    val sources: List<CustomSourceInfo> = emptyList(),
    val activeId: String? = null,
    val activeInfo: CustomSourceInfo? = null,
    val activeCapabilities: ScriptInitInfo? = null,
    val activeError: String? = null,
    val actionError: String? = null,
)
