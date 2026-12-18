package com.selwiro.lxmusic.data.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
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

interface UserSettingsRepository {
    val themeMode: StateFlow<ThemeMode>
    val showSearchHistory: StateFlow<Boolean>
    val showHotSearch: StateFlow<Boolean>

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setShowSearchHistory(enabled: Boolean)

    suspend fun setShowHotSearch(enabled: Boolean)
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

    override val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()
    override val showSearchHistory: StateFlow<Boolean> = _showSearchHistory.asStateFlow()
    override val showHotSearch: StateFlow<Boolean> = _showHotSearch.asStateFlow()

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

    private suspend fun update(block: SharedPreferences.Editor.() -> Unit) {
        withContext(Dispatchers.IO) {
            preferences.edit { block() }
        }
    }

    private fun readThemeMode(): ThemeMode =
        preferences.getString(KEY_THEME_MODE, null)
            ?.let { stored -> ThemeMode.entries.firstOrNull { it.name == stored } }
            ?: ThemeMode.SYSTEM

    private companion object {
        const val PREFERENCES_NAME = "user_settings"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_SHOW_SEARCH_HISTORY = "show_search_history"
        const val KEY_SHOW_HOT_SEARCH = "show_hot_search"
    }
}
