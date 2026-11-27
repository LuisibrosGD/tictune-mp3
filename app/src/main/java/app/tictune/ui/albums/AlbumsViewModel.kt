package app.tictune.ui.albums

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.LibraryRepository
import app.tictune.core.model.Album
import app.tictune.ui.common.ListUiState
import app.tictune.ui.common.asUiState
import app.tictune.ui.common.libraryListState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@HiltViewModel
class AlbumsViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    val uiState: StateFlow<ListUiState<Album>> = combine(
        libraryRepository.observeAlbums(),
        libraryRepository.scanState,
        ::libraryListState,
    ).asUiState(viewModelScope, ListUiState.Loading)

    fun onRescan() {
        viewModelScope.launch { libraryRepository.rescan() }
    }
}
