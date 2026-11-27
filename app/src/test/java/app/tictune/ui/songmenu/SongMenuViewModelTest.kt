package app.tictune.ui.songmenu

import app.cash.turbine.test
import app.tictune.core.fake.FakePlaylistRepository
import app.tictune.ui.testing.MainDispatcherRule
import app.tictune.ui.testing.TestLibraryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class SongMenuViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val library = TestLibraryRepository()
    private val playlists = FakePlaylistRepository(library)
    private val viewModel by lazy { SongMenuViewModel(playlists) }

    private suspend fun song(id: Long) = library.getSongsByIds(listOf(id)).single()

    private suspend fun idsOf(playlistId: Long) =
        playlists.observePlaylistSongs(playlistId).first().map { it.id }

    @Test
    fun `agregar una cancion nueva avisa y cierra la hoja`() = runTest {
        val song = song(1010)
        viewModel.uiState.test {
            viewModel.open(song)
            viewModel.showAddToPlaylist()
            assertEquals(SongMenuStep.ADD_TO_PLAYLIST, expectMostRecentItem().step)

            viewModel.added.test {
                viewModel.addTo(1, "Favoritas")
                assertEquals(AddResult("Favoritas", added = true), awaitItem())
            }

            assertNull(expectMostRecentItem().target)
        }
        assertEquals(listOf(1001L, 1003L, 1005L, 1010L), idsOf(1))
    }

    @Test
    fun `agregar una repetida no la duplica y avisa`() = runTest {
        viewModel.open(song(1001))
        viewModel.added.test {
            viewModel.addTo(1, "Favoritas")

            assertEquals(AddResult("Favoritas", added = false), awaitItem())
        }
        assertEquals(listOf(1001L, 1003L, 1005L), idsOf(1))
    }

    @Test
    fun `nueva playlist la crea con la cancion dentro`() = runTest {
        viewModel.open(song(1010))
        viewModel.showNewPlaylist()
        viewModel.added.test {
            viewModel.createAndAdd("  Viaje ")

            assertEquals(AddResult("Viaje", added = true), awaitItem())
        }
        val created = playlists.observePlaylists().first().first { it.name == "Viaje" }
        assertEquals(listOf(1010L), idsOf(created.id))
    }

    @Test
    fun `cerrar olvida la cancion`() = runTest {
        val song = song(1001)
        viewModel.uiState.test {
            viewModel.open(song)
            viewModel.dismiss()

            assertNull(expectMostRecentItem().target)
        }
    }
}
