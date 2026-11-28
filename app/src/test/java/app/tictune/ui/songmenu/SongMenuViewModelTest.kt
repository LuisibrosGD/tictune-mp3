package app.tictune.ui.songmenu

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import app.tictune.core.contract.PlaylistRepository
import app.tictune.core.fake.FakePlaylistRepository
import app.tictune.core.model.Song
import app.tictune.ui.testing.MainDispatcherRule
import app.tictune.ui.testing.TestLibraryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SongMenuViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val library = TestLibraryRepository()
    private val additions = mutableListOf<Pair<Long, List<Long>>>()
    private val fake = FakePlaylistRepository(library)

    /** El fake de core, anotando cada llamada a `addSongs`. */
    private val playlists = object : PlaylistRepository by fake {
        override suspend fun addSongs(playlistId: Long, songIds: List<Long>): Int {
            additions += playlistId to songIds
            return fake.addSongs(playlistId, songIds)
        }
    }
    private val savedState = SavedStateHandle()
    private val viewModel by lazy { SongMenuViewModel(playlists, savedState) }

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
                assertEquals(AddResult("Favoritas", added = 1, total = 1), awaitItem())
            }

            assertEquals(emptyList<Song>(), expectMostRecentItem().targets)
        }
        assertEquals(listOf(1001L, 1003L, 1005L, 1010L), idsOf(1))
    }

    @Test
    fun `agregar una repetida no la duplica y avisa`() = runTest {
        viewModel.open(song(1001))
        viewModel.added.test {
            viewModel.addTo(1, "Favoritas")

            assertEquals(AddResult("Favoritas", added = 0, total = 1), awaitItem())
        }
        assertEquals(listOf(1001L, 1003L, 1005L), idsOf(1))
    }

    @Test
    fun `nueva playlist la crea con la cancion dentro`() = runTest {
        viewModel.open(song(1010))
        viewModel.showNewPlaylist()
        viewModel.added.test {
            viewModel.createAndAdd("  Viaje ")

            assertEquals(AddResult("Viaje", added = 1, total = 1), awaitItem())
        }
        val created = playlists.observePlaylists().first().first { it.name == "Viaje" }
        assertEquals(listOf(1010L), idsOf(created.id))
    }

    private suspend fun songs(vararg ids: Long) = library.getSongsByIds(ids.toList())

    @Test
    fun `marcar entra en seleccion y desmarcar la ultima sale`() = runTest {
        viewModel.uiState.test {
            viewModel.toggleSelection(1001)
            viewModel.toggleSelection(1002)
            assertEquals(setOf(1001L, 1002L), expectMostRecentItem().selectedIds)

            viewModel.toggleSelection(1001)
            assertEquals(setOf(1002L), expectMostRecentItem().selectedIds)

            viewModel.toggleSelection(1002)
            assertEquals(emptySet<Long>(), expectMostRecentItem().selectedIds)
        }
    }

    @Test
    fun `seleccionar todo marca la lista y salir la vacia`() = runTest {
        viewModel.uiState.test {
            viewModel.toggleSelection(1001)

            viewModel.selectAll(listOf(1001, 1002, 1003))
            assertEquals(setOf(1001L, 1002L, 1003L), expectMostRecentItem().selectedIds)

            viewModel.clearSelection()
            assertEquals(emptySet<Long>(), expectMostRecentItem().selectedIds)
        }
    }

    @Test
    fun `las canciones que ya no estan en la lista salen de la seleccion`() = runTest {
        viewModel.uiState.test {
            viewModel.selectAll(listOf(1001, 1002, 1003))

            viewModel.retainSelection(listOf(1003, 1001, 1010))
            assertEquals(setOf(1001L, 1003L), expectMostRecentItem().selectedIds)

            viewModel.retainSelection(emptyList())
            assertEquals(emptySet<Long>(), expectMostRecentItem().selectedIds)
        }
    }

    @Test
    fun `la seleccion se guarda en el estado de la pantalla`() = runTest {
        viewModel.toggleSelection(1001)

        // Un ViewModel nuevo con el mismo estado guardado, como tras recrear el proceso.
        SongMenuViewModel(playlists, savedState).uiState.test {
            assertEquals(setOf(1001L), expectMostRecentItem().selectedIds)
        }
    }

    @Test
    fun `la hoja recibe las marcadas en el orden visible y cerrarla no las pierde`() = runTest {
        val visible = songs(1012, 1002, 1011, 1010)
        viewModel.uiState.test {
            viewModel.toggleSelection(1010)
            viewModel.toggleSelection(1012)
            viewModel.addSelection(visible)

            val sheet = expectMostRecentItem()
            assertEquals(SongMenuStep.ADD_TO_PLAYLIST, sheet.step)
            assertEquals(listOf(1012L, 1010L), sheet.targets.map { it.id })

            viewModel.dismiss()

            val closed = expectMostRecentItem()
            assertEquals(emptyList<Song>(), closed.targets)
            assertEquals(setOf(1010L, 1012L), closed.selectedIds)
        }
    }

    @Test
    fun `sin nada marcado no se abre la hoja`() = runTest {
        val visible = songs(1010)
        viewModel.uiState.test {
            viewModel.addSelection(visible)

            assertEquals(emptyList<Song>(), expectMostRecentItem().targets)
        }
    }

    @Test
    fun `agregar la seleccion llama una vez en orden visible, avisa y sale del modo`() = runTest {
        val visible = songs(1011, 1001, 1010)
        viewModel.uiState.test {
            viewModel.selectAll(listOf(1010, 1001, 1011))
            viewModel.addSelection(visible)
            viewModel.added.test {
                viewModel.addTo(1, "Favoritas")

                assertEquals(AddResult("Favoritas", added = 2, total = 3), awaitItem())
            }

            assertEquals(emptySet<Long>(), expectMostRecentItem().selectedIds)
        }
        assertEquals(listOf(1L to listOf(1011L, 1001L, 1010L)), additions)
        assertEquals(listOf(1001L, 1003L, 1005L, 1011L, 1010L), idsOf(1))
    }

    @Test
    fun `si entran todas se cuentan todas`() = runTest {
        viewModel.selectAll(listOf(1010, 1011))
        viewModel.addSelection(songs(1010, 1011))
        viewModel.added.test {
            viewModel.addTo(1, "Favoritas")

            assertEquals(AddResult("Favoritas", added = 2, total = 2), awaitItem())
        }
    }

    @Test
    fun `si todas estaban no entra ninguna y tambien sale del modo`() = runTest {
        val visible = songs(1001, 1003)
        viewModel.uiState.test {
            viewModel.selectAll(listOf(1001, 1003))
            viewModel.addSelection(visible)
            viewModel.added.test {
                viewModel.addTo(1, "Favoritas")

                assertEquals(AddResult("Favoritas", added = 0, total = 2), awaitItem())
            }

            assertEquals(emptySet<Long>(), expectMostRecentItem().selectedIds)
        }
        assertEquals(listOf(1001L, 1003L, 1005L), idsOf(1))
    }

    @Test
    fun `nueva playlist con la seleccion la crea con todas en el orden visible`() = runTest {
        val visible = songs(1012, 1002, 1007)
        viewModel.uiState.test {
            viewModel.selectAll(listOf(1002, 1007, 1012))
            viewModel.addSelection(visible)
            viewModel.showNewPlaylist()
            viewModel.added.test {
                viewModel.createAndAdd(" Viaje ")

                assertEquals(AddResult("Viaje", added = 3, total = 3), awaitItem())
            }

            assertEquals(emptySet<Long>(), expectMostRecentItem().selectedIds)
        }
        val created = playlists.observePlaylists().first().first { it.name == "Viaje" }
        assertEquals(listOf(created.id to listOf(1012L, 1002L, 1007L)), additions)
        assertEquals(listOf(1012L, 1002L, 1007L), idsOf(created.id))
    }

    @Test
    fun `cerrar olvida la cancion`() = runTest {
        val song = song(1001)
        viewModel.uiState.test {
            viewModel.open(song)
            viewModel.dismiss()

            assertEquals(emptyList<Song>(), expectMostRecentItem().targets)
        }
    }
}
