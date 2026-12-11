package app.tictune.player.di

import app.tictune.core.contract.PlaybackStatusSource
import app.tictune.core.contract.PlayerController
import app.tictune.core.contract.SleepTimer
import app.tictune.player.DefaultSleepTimer
import app.tictune.player.AndroidAudioFocusGateway
import app.tictune.player.AudioFocusGateway
import app.tictune.player.MediaControllerPlayerController
import app.tictune.player.PlaybackEngine
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PlayerModule {

    @Binds
    @Singleton
    abstract fun bindSleepTimer(impl: DefaultSleepTimer): SleepTimer

    @Binds
    @Singleton
    abstract fun bindPlayerController(impl: MediaControllerPlayerController): PlayerController

    @Binds
    @Singleton
    abstract fun bindPlaybackStatusSource(impl: PlaybackEngine): PlaybackStatusSource

    @Binds
    @Singleton
    abstract fun bindAudioFocusGateway(impl: AndroidAudioFocusGateway): AudioFocusGateway
}
