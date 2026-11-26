package app.tictune.playlists.di

import app.tictune.core.contract.LibraryRepository
import app.tictune.core.contract.PlaylistRepository
import app.tictune.core.fake.FakePlaylistRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object PlaylistsModule {

    @Provides
    @Singleton
    fun providePlaylistRepository(libraryRepository: LibraryRepository): PlaylistRepository =
        FakePlaylistRepository(libraryRepository)
}