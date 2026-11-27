package app.tictune.timeannouncer.di

import android.content.Context
import app.tictune.core.contract.TimeAnnouncer
import app.tictune.timeannouncer.ActivityAppForegroundSource
import app.tictune.timeannouncer.AndroidTtsEngine
import app.tictune.timeannouncer.AppForegroundSource
import app.tictune.timeannouncer.AudioManagerSpeechFocusGateway
import app.tictune.timeannouncer.DefaultTimeAnnouncer
import app.tictune.timeannouncer.SpeechFocusGateway
import app.tictune.timeannouncer.TtsEngineFactory
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class TimeAnnouncerModule {

    @Binds
    @Singleton
    abstract fun bindTimeAnnouncer(implementation: DefaultTimeAnnouncer): TimeAnnouncer

    @Binds
    @Singleton
    abstract fun bindSpeechFocusGateway(implementation: AudioManagerSpeechFocusGateway): SpeechFocusGateway

    @Binds
    @Singleton
    abstract fun bindAppForegroundSource(implementation: ActivityAppForegroundSource): AppForegroundSource
}

@Module
@InstallIn(SingletonComponent::class)
object TtsEngineModule {

    @Provides
    fun provideTtsEngineFactory(@ApplicationContext context: Context): TtsEngineFactory =
        TtsEngineFactory { onInitialized -> AndroidTtsEngine(context, onInitialized) }
}
