package app.tictune.ui.songs

import app.cash.turbine.test
import app.tictune.core.fake.FakePlayerController
import app.tictune.core.fake.FakeSettingsRepository
import app.tictune.core.model.ScanState
import app.tictune.core.model.SongSort
import app.tictune.ui.testing.MainDispatcherRule
import app.tictune.ui.testing.TestLibraryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SongsViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val library = TestLibraryRepository()
    private val settings = FakeSettingsRepository()
    private val player = FakePlayerController()

    private fun viewModel() = SongsViewModel(library, settings, player)

    private fun SongsUiState.content() = this as SongsUiState.Content

    @Test
    fun `muestra las canciones en el orden guardado`() = runTest {
        viewModel().uiState.test {
            val content = expectMostRecentItem().content()

            assertEquals(SongSort.TITLE, content.sort)
            assertEquals("Acordes de humo", content.songs.first().title)
        }
    }

    @Test
    fun `elegir un orden lo guarda y reordena`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            viewModel.onSortSelected(SongSort.DATE_ADDED)

            val content = expectMostRecentItem().content()
            assertEquals(SongSort.DATE_ADDED, content.sort)
            assertEquals(content.songs.maxBy { it.dateAddedEpochSec }, content.songs.first())
        }
        assertEquals(SongSort.DATE_ADDED, settings.settings.first().songSort)
    }

    @Test
    fun `tocar una cancion reproduce la lista visible desde ella`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            val visible = expectMostRecentItem().content().songs

            viewModel.onSongClick(visible[3].id)

            assertEquals(visible, player.queue.value.map { it.song })
            assertEquals(visible[3], player.playbackState.value.currentSong)
            assertEquals(visible[3].id, expectMostRecentItem().content().currentSongId)
        }
    }

    @Test
    fun `aleatorio todo activa aleatorio y suena`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            val visible = expectMostRecentItem().content().songs

            viewModel.onShuffleAll()

            assertTrue(player.playbackState.value.shuffleEnabled)
            assertTrue(player.playbackState.value.isPlaying)
            assertEquals(visible.size, player.queue.value.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `sin canciones esta vacia, y cargando mientras se escanea`() = runTest {
        library.removeAll()
        library.scanState.value = ScanState.SCANNING
        viewModel().uiState.test {
            assertEquals(SongsUiState.Loading, expectMostRecentItem())

            library.scanState.value = ScanState.IDLE

            assertEquals(SongsUiState.Empty(SongSort.TITLE), expectMostRecentItem())
        }
    }

    @Test
    fun `reescanear llama al repositorio`() {
        viewModel().onRescan()

        assertEquals(1, library.rescans)
    }
}
