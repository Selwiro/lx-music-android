package com.selwiro.lxmusic.feature.settings

import com.selwiro.lxmusic.data.settings.ThemeMode
import com.selwiro.lxmusic.data.settings.QualityPreference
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
        assertEquals(QualityPreference.AUTO, state.audioQuality)
    }

    @Test
    fun updatesThemeAndSearchVisibility() {
        viewModel.setThemeMode(ThemeMode.DARK)
        viewModel.setShowSearchHistory(false)
        viewModel.setShowHotSearch(false)
        viewModel.setAudioQuality(QualityPreference.HIGH_320)
        advanceUntilIdle()

        assertEquals(ThemeMode.DARK, repository.themeMode.value)
        assertFalse(repository.showSearchHistory.value)
        assertFalse(repository.showHotSearch.value)
        assertEquals(QualityPreference.HIGH_320, repository.audioQuality.value)
        val state = viewModel.uiState.value
        assertEquals(ThemeMode.DARK, state.themeMode)
        assertFalse(state.showSearchHistory)
        assertFalse(state.showHotSearch)
        assertEquals(QualityPreference.HIGH_320, state.audioQuality)
    }

    private fun advanceUntilIdle() {
        mainDispatcherRule.testDispatcher.scheduler.advanceUntilIdle()
    }
}

private class FakeUserSettingsRepository : UserSettingsRepository {
    override val themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    override val showSearchHistory = MutableStateFlow(true)
    override val showHotSearch = MutableStateFlow(true)
    override val audioQuality = MutableStateFlow(QualityPreference.AUTO)

    override suspend fun setThemeMode(mode: ThemeMode) {
        themeMode.value = mode
    }

    override suspend fun setShowSearchHistory(enabled: Boolean) {
        showSearchHistory.value = enabled
    }

    override suspend fun setShowHotSearch(enabled: Boolean) {
        showHotSearch.value = enabled
    }

    override suspend fun setAudioQuality(preference: QualityPreference) {
        audioQuality.value = preference
    }
}
