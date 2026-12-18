package com.selwiro.lxmusic.di

import com.selwiro.lxmusic.core.source.KwMusicSource
import com.selwiro.lxmusic.core.source.KgMusicSource
import com.selwiro.lxmusic.core.source.MgMusicSource
import com.selwiro.lxmusic.core.source.TxMusicSource
import com.selwiro.lxmusic.core.source.WyMusicSource
import com.selwiro.lxmusic.data.search.DefaultMusicSearchRepository
import com.selwiro.lxmusic.data.search.MusicSearchRepository
import com.selwiro.lxmusic.data.search.SearchHistoryRepository
import com.selwiro.lxmusic.data.search.SharedPreferencesSearchHistoryRepository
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

    @Binds
    @Singleton
    abstract fun bindSearchHistoryRepository(
        implementation: SharedPreferencesSearchHistoryRepository,
    ): SearchHistoryRepository

    companion object {
        @Provides
        @Singleton
        fun provideKwMusicSource(): KwMusicSource = KwMusicSource()

        @Provides
        @Singleton
        fun provideKgMusicSource(): KgMusicSource = KgMusicSource()

        @Provides
        @Singleton
        fun provideTxMusicSource(): TxMusicSource = TxMusicSource()

        @Provides
        @Singleton
        fun provideWyMusicSource(): WyMusicSource = WyMusicSource()

        @Provides
        @Singleton
        fun provideMgMusicSource(): MgMusicSource = MgMusicSource()
    }
}
