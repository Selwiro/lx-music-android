package com.selwiro.lxmusic.di

import com.selwiro.lxmusic.core.source.KwMusicSource
import com.selwiro.lxmusic.data.search.DefaultMusicSearchRepository
import com.selwiro.lxmusic.data.search.MusicSearchRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SearchModule {
    @Binds
    @Singleton
    abstract fun bindMusicSearchRepository(
        implementation: DefaultMusicSearchRepository,
    ): MusicSearchRepository

    companion object {
        @Provides
        @Singleton
        fun provideKwMusicSource(): KwMusicSource = KwMusicSource()
    }
}
