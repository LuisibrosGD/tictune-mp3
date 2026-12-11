package app.tictune.ui.player

import app.tictune.core.fake.FakeLibraryRepository
import app.tictune.core.fake.FakePlayerController
import app.tictune.core.fake.FakePlaylistRepository
import app.tictune.core.model.QueueSource
import app.tictune.core.model.SongSort
import app.tictune.core.model.SourceKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerExtrasViewModelTest {

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `shows where the queue came from and the heart toggles the favorites playlist`() = runTest {
        val player = FakePlayerController()
        val playlists = FakePlaylistRepository(FakeLibraryRepository())
        val viewModel = PlayerExtrasViewModel(player, playlists)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        val songs = FakeLibraryRepository().observeSongs(SongSort.TITLE).first().take(3)
        val source = QueueSource(SourceKind.PLAYLIST, "Viaje")
        player.playSongs(songs, source = source)

        assertEquals(source, viewModel.uiState.value.source)
        assertEquals(3, viewModel.uiState.value.queue.size)

        val before = viewModel.uiState.value.isFavorite
        viewModel.onToggleFavorite()
        testScheduler.advanceUntilIdle()
        assertEquals(!before, viewModel.uiState.value.isFavorite)
        viewModel.onToggleFavorite()
        testScheduler.advanceUntilIdle()
        assertEquals(before, viewModel.uiState.value.isFavorite)
        assertFalse(viewModel.uiState.value.queue.isEmpty())
        assertTrue(playlists.observePlaylists().first().any { it.name == FAVORITES_PLAYLIST })
    }
}
