package com.selwiro.lxmusic.di

import android.content.Context
import com.selwiro.lxmusic.data.source.CustomSourceStore
import com.selwiro.lxmusic.data.source.FileCustomSourceStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object CustomSourceModule {
    @Provides
    @Singleton
    fun provideCustomSourceStore(
        @ApplicationContext context: Context,
    ): CustomSourceStore = FileCustomSourceStore(File(context.filesDir, "custom_sources"))
}
