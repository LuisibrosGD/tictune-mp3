package app.tictune.library.di

import app.tictune.core.contract.LibraryRepository
import app.tictune.library.LibraryDataSource
import app.tictune.library.MediaStoreDataSource
import app.tictune.library.MediaStoreLibraryRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class LibraryModule {

    @Binds
    @Singleton
    abstract fun bindLibraryDataSource(implementation: MediaStoreDataSource): LibraryDataSource

    @Binds
    @Singleton
    abstract fun bindLibraryRepository(implementation: MediaStoreLibraryRepository): LibraryRepository
}
