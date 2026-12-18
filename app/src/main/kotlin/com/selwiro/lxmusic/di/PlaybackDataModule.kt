package com.selwiro.lxmusic.di

import android.content.Context
import com.selwiro.lxmusic.data.playback.FilePlaybackStateStore
import com.selwiro.lxmusic.data.playback.FilePlaybackUrlCache
import com.selwiro.lxmusic.data.playback.PlaybackStateStore
import com.selwiro.lxmusic.data.playback.PlaybackUrlCache
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object PlaybackDataModule {
    @Provides
    @Singleton
    fun providePlaybackStateStore(
        @ApplicationContext context: Context,
    ): PlaybackStateStore = FilePlaybackStateStore(
        File(context.filesDir, "playback_state.json"),
    )

    @Provides
    @Singleton
    fun providePlaybackUrlCache(
        @ApplicationContext context: Context,
    ): PlaybackUrlCache = FilePlaybackUrlCache(
        File(context.filesDir, "playback_url_cache.json"),
    )
}
