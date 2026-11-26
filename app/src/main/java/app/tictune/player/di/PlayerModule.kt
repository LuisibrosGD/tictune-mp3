package app.tictune.player.di

import app.tictune.core.contract.PlaybackStatusSource
import app.tictune.core.contract.PlayerController
import app.tictune.core.fake.FakePlaybackStatusSource
import app.tictune.core.fake.FakePlayerController
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object PlayerModule {

    @Provides
    @Singleton
    fun providePlayerController(): PlayerController = FakePlayerController()

    @Provides
    @Singleton
    fun providePlaybackStatusSource(): PlaybackStatusSource = FakePlaybackStatusSource()
}