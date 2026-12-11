package app.tictune.ui.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.LibraryRepository
import app.tictune.core.contract.PlayerController
import app.tictune.core.model.QueueSource
import app.tictune.core.model.SearchResults
import app.tictune.core.model.SourceKind
import app.tictune.ui.common.asUiState
import app.tictune.ui.common.currentSongId
import app.tictune.ui.common.playFrom
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update

enum class SearchSection { SONGS, ALBUMS, ARTISTS }

sealed interface SearchUiState {
    data object Initial : SearchUiState
    data class NoResults(val query: String) : SearchUiState
    data class Results(
        val results: SearchResults,
        /** Secciones desplegadas con «Ver todo». */
        val expanded: Set<SearchSection>,
        val currentSongId: Long?,
    ) : SearchUiState
}

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    libraryRepository: LibraryRepository,
    private val playerController: PlayerController,
) : ViewModel() {

    private val query: StateFlow<String> = savedStateHandle.getStateFlow(KEY_QUERY, "")

    /**
     * Texto con el que empieza el campo. Después manda la pantalla: un campo alimentado desde un
     * flujo pierde letras y mueve el cursor al escribir deprisa.
     */
    val initialQuery: String get() = query.value

    private val expanded = MutableStateFlow(emptySet<SearchSection>())

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private val found = query
        .map { it.trim() }
        .distinctUntilChanged()
        // Una búsqueda por cada pausa al escribir (CA-7.2); borrar responde al instante.
        .debounce { if (it.isEmpty()) 0L else DEBOUNCE_MS }
        .mapLatest { term -> term to if (term.isEmpty()) null else libraryRepository.search(term) }

    val uiState: StateFlow<SearchUiState> = combine(
        found,
        expanded,
        playerController.currentSongId(),
    ) { (term, results), expandedSections, currentSongId ->
        when {
            results == null -> SearchUiState.Initial
            results.isEmpty -> SearchUiState.NoResults(term)
            else -> SearchUiState.Results(results, expandedSections, currentSongId)
        }
    }.asUiState(viewModelScope, SearchUiState.Initial)

    fun onQueryChange(text: String) {
        if (text.trim() != query.value.trim()) expanded.value = emptySet()
        savedStateHandle[KEY_QUERY] = text
    }

    fun onShowAll(section: SearchSection) {
        expanded.update { it + section }
    }

    /** La cola son todas las canciones encontradas, también las que aún no se han desplegado (CA-7.3). */
    fun onSongClick(songId: Long) {
        val songs = (uiState.value as? SearchUiState.Results)?.results?.songs.orEmpty()
        playerController.playFrom(songs, songId, QueueSource(SourceKind.SEARCH))
    }

    private companion object {
        const val KEY_QUERY = "query"
        const val DEBOUNCE_MS = 300L
    }
}
