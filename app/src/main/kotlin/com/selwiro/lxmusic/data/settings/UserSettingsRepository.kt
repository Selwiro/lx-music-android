package com.selwiro.lxmusic.data.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.selwiro.lxmusic.core.source.AudioQuality
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class QualityPreference {
    AUTO,
    STANDARD_128,
    HIGH_320,
    FLAC,
    FLAC_24BIT,
    ;

    fun toAudioQuality(): AudioQuality? = when (this) {
        AUTO -> null
        STANDARD_128 -> AudioQuality.STANDARD_128
        HIGH_320 -> AudioQuality.HIGH_320
        FLAC -> AudioQuality.FLAC
        FLAC_24BIT -> AudioQuality.FLAC_24BIT
    }
}

interface UserSettingsRepository {
    val themeMode: StateFlow<ThemeMode>
    val showSearchHistory: StateFlow<Boolean>
    val showHotSearch: StateFlow<Boolean>
    val audioQuality: StateFlow<QualityPreference>

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setShowSearchHistory(enabled: Boolean)

    suspend fun setShowHotSearch(enabled: Boolean)

    suspend fun setAudioQuality(preference: QualityPreference)
}

@Singleton
class SharedPreferencesUserSettingsRepository @Inject constructor(
    @ApplicationContext context: Context,
) : UserSettingsRepository {
    private val preferences =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val _themeMode = MutableStateFlow(readThemeMode())
    private val _showSearchHistory = MutableStateFlow(
        preferences.getBoolean(KEY_SHOW_SEARCH_HISTORY, true),
    )
    private val _showHotSearch = MutableStateFlow(
        preferences.getBoolean(KEY_SHOW_HOT_SEARCH, true),
    )
    private val _audioQuality = MutableStateFlow(readAudioQuality())

    override val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()
    override val showSearchHistory: StateFlow<Boolean> = _showSearchHistory.asStateFlow()
    override val showHotSearch: StateFlow<Boolean> = _showHotSearch.asStateFlow()
    override val audioQuality: StateFlow<QualityPreference> = _audioQuality.asStateFlow()

    override suspend fun setThemeMode(mode: ThemeMode) {
        update { putString(KEY_THEME_MODE, mode.name) }
        _themeMode.value = mode
    }

    override suspend fun setShowSearchHistory(enabled: Boolean) {
        update { putBoolean(KEY_SHOW_SEARCH_HISTORY, enabled) }
        _showSearchHistory.value = enabled
    }

    override suspend fun setShowHotSearch(enabled: Boolean) {
        update { putBoolean(KEY_SHOW_HOT_SEARCH, enabled) }
        _showHotSearch.value = enabled
    }

    override suspend fun setAudioQuality(preference: QualityPreference) {
        update { putString(KEY_AUDIO_QUALITY, preference.name) }
        _audioQuality.value = preference
    }

    private suspend fun update(block: SharedPreferences.Editor.() -> Unit) {
        withContext(Dispatchers.IO) {
            preferences.edit { block() }
        }
    }

    private fun readThemeMode(): ThemeMode =
        preferences.getString(KEY_THEME_MODE, null)
            ?.let { stored -> ThemeMode.entries.firstOrNull { it.name == stored } }
            ?: ThemeMode.SYSTEM

    private fun readAudioQuality(): QualityPreference =
        preferences.getString(KEY_AUDIO_QUALITY, null)
            ?.let { stored -> QualityPreference.entries.firstOrNull { it.name == stored } }
            ?: QualityPreference.AUTO

    private companion object {
        const val PREFERENCES_NAME = "user_settings"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_SHOW_SEARCH_HISTORY = "show_search_history"
        const val KEY_SHOW_HOT_SEARCH = "show_hot_search"
        const val KEY_AUDIO_QUALITY = "audio_quality"
    }
}
