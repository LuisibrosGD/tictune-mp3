package app.tictune.ui.search

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import app.tictune.core.fake.FakePlayerController
import app.tictune.ui.testing.MainDispatcherRule
import app.tictune.ui.testing.TestLibraryRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule(StandardTestDispatcher())

    private val library = TestLibraryRepository()
    private val player = FakePlayerController()
    private val savedState = SavedStateHandle()

    private fun viewModel() = SearchViewModel(savedState, library, player)

    @Test
    fun `busca una sola vez por cada pausa de 300 ms`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }

        listOf("m", "ma", "mar", "mare").forEach {
            viewModel.onQueryChange(it)
            advanceTimeBy(100)
        }
        runCurrent()
        assertTrue(library.searches.isEmpty())

        advanceTimeBy(300)
        runCurrent()
        assertEquals(listOf("mare"), library.searches)

        viewModel.onQueryChange("marea")
        advanceTimeBy(299)
        runCurrent()
        assertEquals(listOf("mare"), library.searches)

        advanceTimeBy(2)
        runCurrent()
        assertEquals(listOf("mare", "marea"), library.searches)
    }

    @Test
    fun `sin texto es el estado inicial y no busca`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.uiState.test {
            viewModel.onQueryChange("   ")
            advanceUntilIdle()

            assertEquals(SearchUiState.Initial, expectMostRecentItem())
            assertTrue(library.searches.isEmpty())
        }
    }

    @Test
    fun `sin coincidencias lo dice con el texto`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.uiState.test {
            viewModel.onQueryChange("zzz")
            advanceUntilIdle()

            assertEquals(SearchUiState.NoResults("zzz"), expectMostRecentItem())
        }
    }

    @Test
    fun `borrar vuelve al estado inicial al instante`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.uiState.test {
            viewModel.onQueryChange("marea")
            advanceUntilIdle()
            assertTrue(expectMostRecentItem() is SearchUiState.Results)

            viewModel.onQueryChange("")
            runCurrent()

            assertEquals(SearchUiState.Initial, expectMostRecentItem())
        }
    }

    @Test
    fun `tocar una cancion reproduce todos los resultados de canciones`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.uiState.test {
            viewModel.onQueryChange("mar")
            advanceUntilIdle()
            val songs = (expectMostRecentItem() as SearchUiState.Results).results.songs
            assertTrue(songs.size > 5)

            viewModel.onSongClick(songs[1].id)

            assertEquals(songs, player.queue.value.map { it.song })
            assertEquals(songs[1], player.playbackState.value.currentSong)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `ver todo despliega la seccion y otra busqueda la repliega`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.uiState.test {
            viewModel.onQueryChange("mar")
            advanceUntilIdle()
            viewModel.onShowAll(SearchSection.SONGS)
            runCurrent()
            assertEquals(setOf(SearchSection.SONGS), (expectMostRecentItem() as SearchUiState.Results).expanded)

            viewModel.onQueryChange("marea")
            advanceUntilIdle()
            assertTrue((expectMostRecentItem() as SearchUiState.Results).expanded.isEmpty())
        }
    }

    @Test
    fun `el texto se conserva en el estado guardado`() {
        viewModel().onQueryChange("costa")

        assertEquals("costa", viewModel().initialQuery)
    }
}
