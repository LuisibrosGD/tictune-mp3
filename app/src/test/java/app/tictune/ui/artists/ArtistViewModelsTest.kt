package app.tictune.ui.artists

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

class ArtistViewModelsTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val library = TestLibraryRepository()
    private val player = FakePlayerController()

    private fun detail() = ArtistDetailViewModel(SavedStateHandle(mapOf("artistId" to 1L)), library, player)

    private fun ArtistDetailUiState.content() = this as ArtistDetailUiState.Content

    @Test
    fun `lista los artistas`() = runTest {
        ArtistsViewModel(library).uiState.test {
            assertEquals(4, (expectMostRecentItem() as ListUiState.Content).items.size)
        }
    }

    @Test
    fun `el detalle trae sus albumes y canciones`() = runTest {
        detail().uiState.test {
            val content = expectMostRecentItem().content()

            assertEquals("Lucía Mar", content.artist.name)
            assertEquals(2, content.albums.size)
            assertEquals(12, content.songs.size)
        }
    }

    @Test
    fun `tocar una cancion reproduce las del artista desde ella`() = runTest {
        val viewModel = detail()
        viewModel.uiState.test {
            val content = expectMostRecentItem().content()

            viewModel.onSongClick(content.songs[5].id)

            assertEquals(content.songs, player.queue.value.map { it.song })
            assertEquals(content.songs[5], player.playbackState.value.currentSong)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `aleatorio baraja las canciones del artista`() = runTest {
        val viewModel = detail()
        viewModel.uiState.test {
            expectMostRecentItem()

            viewModel.onShuffle()

            assertTrue(player.playbackState.value.shuffleEnabled)
            assertEquals(12, player.queue.value.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `si el artista desaparece el detalle lo avisa`() = runTest {
        detail().uiState.test {
            expectMostRecentItem()

            library.removeAll()

            assertEquals(ArtistDetailUiState.Gone, expectMostRecentItem())
        }
    }
}
