package app.tictune.playlists.di

import android.content.Context
import app.tictune.core.contract.PlaylistRepository
import app.tictune.playlists.PlaylistDao
import app.tictune.playlists.RoomPlaylistRepository
import app.tictune.playlists.TicTuneDatabase
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PlaylistsModule {

    @Binds
    @Singleton
    abstract fun bindPlaylistRepository(implementation: RoomPlaylistRepository): PlaylistRepository

    companion object {

        @Provides
        @Singleton
        fun provideDatabase(@ApplicationContext context: Context): TicTuneDatabase =
            TicTuneDatabase.build(context)

        @Provides
        @Singleton
        fun providePlaylistDao(database: TicTuneDatabase): PlaylistDao = database.playlistDao()
    }
}
