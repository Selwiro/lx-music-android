package com.selwiro.lxmusic.feature.settings

import com.selwiro.lxmusic.data.settings.ThemeMode

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val showSearchHistory: Boolean = true,
    val showHotSearch: Boolean = true,
)
