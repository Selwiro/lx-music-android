package com.selwiro.lxmusic.di

import com.selwiro.lxmusic.data.catalog.DefaultMusicCatalogRepository
import com.selwiro.lxmusic.data.catalog.MusicCatalogRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CatalogModule {
    @Binds
    @Singleton
    abstract fun bindMusicCatalogRepository(
        implementation: DefaultMusicCatalogRepository,
    ): MusicCatalogRepository
}
