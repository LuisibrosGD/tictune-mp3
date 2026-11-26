package app.tictune.timeannouncer.di

import app.tictune.core.contract.TimeAnnouncer
import app.tictune.core.fake.FakeTimeAnnouncer
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object TimeAnnouncerModule {

    @Provides
    @Singleton
    fun provideTimeAnnouncer(): TimeAnnouncer = FakeTimeAnnouncer()
}