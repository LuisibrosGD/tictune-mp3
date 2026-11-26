package app.tictune.library.di

import app.tictune.core.contract.LibraryRepository
import app.tictune.core.fake.FakeLibraryRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object LibraryModule {

    @Provides
    @Singleton
    fun provideLibraryRepository(): LibraryRepository = FakeLibraryRepository()
}