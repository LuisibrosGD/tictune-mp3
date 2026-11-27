package app.tictune.ui.playlists

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import app.tictune.core.contract.PlaylistRepository
import app.tictune.core.fake.FakePlayerController
import app.tictune.core.fake.FakePlaylistRepository
import app.tictune.ui.testing.MainDispatcherRule
import app.tictune.ui.testing.TestLibraryRepository
import java.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PlaylistDetailViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val fake = FakePlaylistRepository(TestLibraryRepository())
    private val moves = mutableListOf<Pair<Int, Int>>()
    private val playlists = object : PlaylistRepository by fake {
        override suspend fun moveSong(playlistId: Long, fromIndex: Int, toIndex: Int) {
            moves += fromIndex to toIndex
            fake.moveSong(playlistId, fromIndex, toIndex)
        }
    }
    private val player = FakePlayerController()

    private fun viewModel() = PlaylistDetailViewModel(
        SavedStateHandle(mapOf("playlistId" to 1L)),
        playlists,
        player,
        Clock.systemUTC(),
    )

    private fun ReceiveTurbine<PlaylistDetailUiState>.content() =
        expectMostRecentItem() as PlaylistDetailUiState.Content

    @Test
    fun `quitar avisa con la posicion y deshacer la devuelve ahi`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            val before = content().songs.map { it.id }

            viewModel.removedSongs.test {
                viewModel.onRemove(before[1])
                assertEquals(RemovedSong(before[1], 1), awaitItem())
            }
            assertEquals(listOf(before[0], before[2]), content().songs.map { it.id })

            viewModel.onUndoRemove(RemovedSong(before[1], 1))

            assertEquals(before, content().songs.map { it.id })
        }
    }

    @Test
    fun `soltar una fila mueve una sola vez con los indices visibles`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            val before = content().songs.map { it.id }

            viewModel.onMove(before[2], 0)

            assertEquals(listOf(2 to 0), moves)
            assertEquals(listOf(before[2], before[0], before[1]), content().songs.map { it.id })
        }
    }

    @Test
    fun `soltar en la misma posicion no escribe`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            val ids = content().songs.map { it.id }

            viewModel.onMove(ids[1], 1)

            assertTrue(moves.isEmpty())
        }
    }

    @Test
    fun `reproducir y aleatorio usan el orden de la playlist`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            val songs = content().songs

            viewModel.onPlay()
            assertEquals(songs, player.queue.value.map { it.song })
            assertEquals(0, player.playbackState.value.currentIndex)

            viewModel.onSongClick(songs[2].id)
            assertEquals(songs[2], player.playbackState.value.currentSong)

            viewModel.onShuffle()
            assertTrue(player.playbackState.value.shuffleEnabled)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(3, fake.observePlaylistSongs(1L).first().size)
    }

    @Test
    fun `el modo edicion se activa y se cierra`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            viewModel.onEditingChange(true)
            assertTrue(content().isEditing)

            viewModel.onEditingChange(false)
            assertFalse(content().isEditing)
        }
    }

    @Test
    fun `renombrar actualiza el nombre`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            viewModel.onRename("Bus")

            assertEquals("Bus", content().playlist.name)
        }
    }

    @Test
    fun `eliminar cierra el detalle`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            viewModel.onDelete()

            assertEquals(PlaylistDetailUiState.Gone, expectMostRecentItem())
        }
    }
}
