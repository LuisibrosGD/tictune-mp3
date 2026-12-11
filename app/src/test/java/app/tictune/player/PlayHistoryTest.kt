package app.tictune.player

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import app.tictune.core.fake.FakeLibraryRepository
import app.tictune.core.fake.FakePlayerController
import app.tictune.core.model.SongSort
import java.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayHistoryTest {

    /** En memoria: el DataStore de archivo no puede reescribirse varias veces seguidas en Windows. */
    private class InMemoryPreferences : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = state

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            transform(state.value).also { state.value = it }
    }

    @Test
    fun `a song counts after thirty seconds and the lists follow count and time`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store = InMemoryPreferences()
        val player = FakePlayerController()
        val history = PlayHistory(player, store, Clock.systemUTC(), dispatcher)
        history.start()
        val songs = FakeLibraryRepository().observeSongs(SongSort.TITLE).first().take(2)
        val (first, second) = songs.map { it.id }

        fun listen(index: Int, untilMs: Long) {
            player.playSongs(songs, startIndex = index)
            advanceUntilIdle()
            player.seekTo(untilMs)
            advanceUntilIdle()
        }
        listen(0, 31_000)
        listen(1, 5_000) // saltada: no cuenta
        assertEquals(listOf(first), history.recent.first())

        listen(0, 0)
        listen(0, 31_000)
        Thread.sleep(5) // que la última no comparta milisegundo con la anterior
        listen(1, 31_000)

        assertEquals(listOf(first, second), history.mostPlayed.first())
        assertEquals(listOf(second, first), history.recent.first())
    }
}
