package com.selwiro.lxmusic.feature.settings

import com.selwiro.lxmusic.data.settings.ThemeMode
import com.selwiro.lxmusic.data.settings.UserSettingsRepository
import com.selwiro.lxmusic.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var repository: FakeUserSettingsRepository
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() {
        repository = FakeUserSettingsRepository()
        viewModel = SettingsViewModel(repository)
    }

    @Test
    fun exposesInitialSettings() {
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(ThemeMode.SYSTEM, state.themeMode)
        assertTrue(state.showSearchHistory)
        assertTrue(state.showHotSearch)
    }

    @Test
    fun updatesThemeAndSearchVisibility() {
        viewModel.setThemeMode(ThemeMode.DARK)
        viewModel.setShowSearchHistory(false)
        viewModel.setShowHotSearch(false)
        advanceUntilIdle()

        assertEquals(ThemeMode.DARK, repository.themeMode.value)
        assertFalse(repository.showSearchHistory.value)
        assertFalse(repository.showHotSearch.value)
        val state = viewModel.uiState.value
        assertEquals(ThemeMode.DARK, state.themeMode)
        assertFalse(state.showSearchHistory)
        assertFalse(state.showHotSearch)
    }

    private fun advanceUntilIdle() {
        mainDispatcherRule.testDispatcher.scheduler.advanceUntilIdle()
    }
}

private class FakeUserSettingsRepository : UserSettingsRepository {
    override val themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    override val showSearchHistory = MutableStateFlow(true)
    override val showHotSearch = MutableStateFlow(true)

    override suspend fun setThemeMode(mode: ThemeMode) {
        themeMode.value = mode
    }

    override suspend fun setShowSearchHistory(enabled: Boolean) {
        showSearchHistory.value = enabled
    }

    override suspend fun setShowHotSearch(enabled: Boolean) {
        showHotSearch.value = enabled
    }
}
