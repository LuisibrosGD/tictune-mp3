package app.tictune.player

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.tictune.core.fake.FakeLibraryRepository
import app.tictune.core.fake.FakePlayerController
import app.tictune.core.model.RepeatMode
import app.tictune.core.model.Song
import app.tictune.core.model.SongSort
import kotlinx.coroutines.CoroutineScope
import okio.Path.Companion.toPath
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackMemoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val library = FakeLibraryRepository()

    private suspend fun songs(): List<Song> = library.observeSongs(SongSort.TITLE).first().take(3)

    private fun TestScope.store() = PreferenceDataStoreFactory.createWithPath(scope = CoroutineScope(StandardTestDispatcher(testScheduler))) {
        folder.root.resolve("memory.preferences_pb").absolutePath.toPath()
    }

    @Test
    fun `what was playing comes back paused on the same song and minute`() = runTest {
        val store = store()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val first = FakePlayerController()
        PlaybackMemory(first, library, store, dispatcher).start()
        advanceUntilIdle()
        val songs = songs()
        first.playSongs(songs, startIndex = 1)
        first.setRepeatMode(RepeatMode.ALL)
        first.seekTo(42_000)
        first.pause()
        advanceUntilIdle()

        val reopened = FakePlayerController()
        PlaybackMemory(reopened, library, store, dispatcher).start()
        advanceUntilIdle()

        assertEquals(songs.map { it.id }, reopened.queue.value.map { it.song.id })
        assertEquals(songs[1].id, reopened.playbackState.value.currentSong?.id)
        assertEquals(42_000, reopened.playbackState.value.positionMs)
        assertEquals(RepeatMode.ALL, reopened.playbackState.value.repeatMode)
        assertFalse(reopened.playbackState.value.isPlaying)

        // La notificación descartada vacía el reproductor sin matar el proceso.
        val memory = PlaybackMemory(reopened, library, store, dispatcher)
        memory.start()
        advanceUntilIdle()
        reopened.playSongs(emptyList())
        advanceUntilIdle()
        memory.start()
        advanceUntilIdle()

        assertEquals(songs[1].id, reopened.playbackState.value.currentSong?.id)
    }
}
