package app.tictune.ui.albums

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import app.tictune.core.fake.FakePlayerController
import app.tictune.ui.common.ListUiState
import app.tictune.ui.testing.MainDispatcherRule
import app.tictune.ui.testing.TestLibraryRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AlbumViewModelsTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val library = TestLibraryRepository()
    private val player = FakePlayerController()

    private fun detail() = AlbumDetailViewModel(SavedStateHandle(mapOf("albumId" to 101L)), library, player)

    private fun AlbumDetailUiState.content() = this as AlbumDetailUiState.Content

    @Test
    fun `la lista de albumes pasa a vacia cuando no queda musica`() = runTest {
        AlbumsViewModel(library).uiState.test {
            assertEquals(5, (expectMostRecentItem() as ListUiState.Content).items.size)

            library.removeAll()

            assertEquals(ListUiState.Empty, expectMostRecentItem())
        }
    }

    @Test
    fun `reproducir empieza en la pista 1 con la cola del album`() = runTest {
        val viewModel = detail()
        viewModel.uiState.test {
            val content = expectMostRecentItem().content()
            assertEquals("Costa Verde", content.album.title)

            viewModel.onPlay()

            assertEquals(content.songs, player.queue.value.map { it.song })
            assertEquals(1, player.playbackState.value.currentSong?.trackNumber)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `aleatorio baraja la cola del album`() = runTest {
        val viewModel = detail()
        viewModel.uiState.test {
            val content = expectMostRecentItem().content()

            viewModel.onShuffle()

            assertTrue(player.playbackState.value.shuffleEnabled)
            assertEquals(content.songs.toSet(), player.queue.value.map { it.song }.toSet())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `tocar una pista reproduce desde ella`() = runTest {
        val viewModel = detail()
        viewModel.uiState.test {
            val content = expectMostRecentItem().content()

            viewModel.onSongClick(content.songs[2].id)

            assertEquals(2, player.playbackState.value.currentIndex)
            assertEquals(content.songs, player.queue.value.map { it.song })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `si el album desaparece el detalle lo avisa`() = runTest {
        detail().uiState.test {
            assertTrue(expectMostRecentItem() is AlbumDetailUiState.Content)

            library.removeAll()

            assertEquals(AlbumDetailUiState.Gone, expectMostRecentItem())
        }
    }
}
