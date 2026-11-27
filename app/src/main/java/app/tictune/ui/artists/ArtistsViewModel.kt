package app.tictune.ui.artists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.LibraryRepository
import app.tictune.core.model.Artist
import app.tictune.ui.common.ListUiState
import app.tictune.ui.common.asUiState
import app.tictune.ui.common.libraryListState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@HiltViewModel
class ArtistsViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    val uiState: StateFlow<ListUiState<Artist>> = combine(
        libraryRepository.observeArtists(),
        libraryRepository.scanState,
        ::libraryListState,
    ).asUiState(viewModelScope, ListUiState.Loading)

    fun onRescan() {
        viewModelScope.launch { libraryRepository.rescan() }
    }
}
