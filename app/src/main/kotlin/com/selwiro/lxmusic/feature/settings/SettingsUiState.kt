package com.selwiro.lxmusic.feature.settings

import com.selwiro.lxmusic.data.settings.ThemeMode
import com.selwiro.lxmusic.data.settings.QualityPreference

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val showSearchHistory: Boolean = true,
    val showHotSearch: Boolean = true,
    val audioQuality: QualityPreference = QualityPreference.AUTO,
)
