package app.tictune.ui.playlists

import app.cash.turbine.test
import app.tictune.core.fake.FakePlaylistRepository
import app.tictune.ui.common.ListUiState
import app.tictune.ui.testing.MainDispatcherRule
import app.tictune.ui.testing.TestLibraryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PlaylistsViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val playlists = FakePlaylistRepository(TestLibraryRepository())
    private val viewModel by lazy { PlaylistsViewModel(playlists) }

    @Test
    fun `crear una playlist la pone arriba y abre su detalle`() = runTest {
        viewModel.createdPlaylists.test {
            viewModel.onCreate("  Verano  ")

            val id = awaitItem()
            val first = playlists.observePlaylists().first().first()
            assertEquals(id, first.id)
            assertEquals("Verano", first.name)
        }
    }

    @Test
    fun `un nombre en blanco no crea nada`() = runTest {
        viewModel.onCreate("   ")

        assertEquals(3, playlists.observePlaylists().first().size)
    }

    @Test
    fun `lista las playlists`() = runTest {
        viewModel.uiState.test {
            assertEquals(3, (expectMostRecentItem() as ListUiState.Content).items.size)
        }
    }
}
