package com.selwiro.lxmusic.di

import com.selwiro.lxmusic.data.settings.SharedPreferencesUserSettingsRepository
import com.selwiro.lxmusic.data.settings.UserSettingsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SettingsModule {
    @Binds
    @Singleton
    abstract fun bindUserSettingsRepository(
        implementation: SharedPreferencesUserSettingsRepository,
    ): UserSettingsRepository
}
