package com.selwiro.lxmusic.di

import android.content.Context
import com.selwiro.lxmusic.data.library.FileMusicLibraryRepository
import com.selwiro.lxmusic.data.library.MusicLibraryRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object LibraryModule {
    @Provides
    @Singleton
    fun provideMusicLibraryRepository(
        @ApplicationContext context: Context,
    ): MusicLibraryRepository = FileMusicLibraryRepository(
        File(context.filesDir, "music_library.json"),
    )
}
