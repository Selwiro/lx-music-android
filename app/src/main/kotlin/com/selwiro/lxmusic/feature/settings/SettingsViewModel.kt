package com.selwiro.lxmusic.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.selwiro.lxmusic.data.settings.ThemeMode
import com.selwiro.lxmusic.data.settings.QualityPreference
import com.selwiro.lxmusic.data.settings.UserSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: UserSettingsRepository,
) : ViewModel() {
    val uiState: StateFlow<SettingsUiState> = combine(
        repository.themeMode,
        repository.showSearchHistory,
        repository.showHotSearch,
        repository.audioQuality,
    ) { themeMode, showSearchHistory, showHotSearch, audioQuality ->
        SettingsUiState(
            themeMode = themeMode,
            showSearchHistory = showSearchHistory,
            showHotSearch = showHotSearch,
            audioQuality = audioQuality,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = SettingsUiState(
            themeMode = repository.themeMode.value,
            showSearchHistory = repository.showSearchHistory.value,
            showHotSearch = repository.showHotSearch.value,
            audioQuality = repository.audioQuality.value,
        ),
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setShowSearchHistory(enabled: Boolean) {
        viewModelScope.launch { repository.setShowSearchHistory(enabled) }
    }

    fun setShowHotSearch(enabled: Boolean) {
        viewModelScope.launch { repository.setShowHotSearch(enabled) }
    }

    fun setAudioQuality(preference: QualityPreference) {
        viewModelScope.launch { repository.setAudioQuality(preference) }
    }
}
