package app.tictune.ui.queue

import app.cash.turbine.test
import app.tictune.core.fake.FakePlayerController
import app.tictune.ui.testing.MainDispatcherRule
import app.tictune.ui.testing.TestLibraryRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class QueueViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val player = FakePlayerController()

    private suspend fun play() = player.playSongs(TestLibraryRepository().allSongs().take(4))

    private fun QueueUiState.content() = this as QueueUiState.Content

    private fun QueueUiState.ids() = content().items.map { it.entryId }

    @Test
    fun `resalta la cancion actual y salta a la tocada`() = runTest {
        play()
        val viewModel = QueueViewModel(player)
        viewModel.uiState.test {
            val ids = expectMostRecentItem().ids()

            viewModel.onEntryClick(ids[2])

            val items = expectMostRecentItem().content().items
            assertEquals(listOf(false, false, true, false), items.map { it.isCurrent })
        }
    }

    @Test
    fun `mover y quitar usan la posicion actual de la entrada`() = runTest {
        play()
        val viewModel = QueueViewModel(player)
        viewModel.uiState.test {
            val ids = expectMostRecentItem().ids()

            viewModel.onMove(ids[3], 1)
            assertEquals(listOf(ids[0], ids[3], ids[1], ids[2]), expectMostRecentItem().ids())

            viewModel.onRemove(ids[1])
            assertEquals(listOf(ids[0], ids[3], ids[2]), expectMostRecentItem().ids())
        }
    }

    @Test
    fun `una entrada que ya no esta se ignora`() = runTest {
        play()
        val viewModel = QueueViewModel(player)
        viewModel.uiState.test {
            val ids = expectMostRecentItem().ids()

            viewModel.onRemove("otra")
            viewModel.onMove("otra", 0)

            assertEquals(ids, player.queue.value.map { it.entryId })
        }
    }

    @Test
    fun `sin entradas la cola esta vacia`() = runTest {
        QueueViewModel(player).uiState.test {
            assertEquals(QueueUiState.Empty, expectMostRecentItem())
        }
    }
}
