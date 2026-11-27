package app.tictune.ui.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.PlaylistRepository
import app.tictune.core.model.Playlist
import app.tictune.ui.common.ListUiState
import app.tictune.ui.common.asUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

@HiltViewModel
class PlaylistsViewModel @Inject constructor(
    private val playlistRepository: PlaylistRepository,
) : ViewModel() {

    val uiState: StateFlow<ListUiState<Playlist>> = playlistRepository.observePlaylists()
        .map { playlists ->
            if (playlists.isEmpty()) ListUiState.Empty else ListUiState.Content(playlists)
        }
        .asUiState(viewModelScope, ListUiState.Loading)

    private val created = Channel<Long>(Channel.BUFFERED)

    /** Ids de las playlists recién creadas, para abrir su detalle (CA-5.1). */
    val createdPlaylists: Flow<Long> = created.receiveAsFlow()

    fun onCreate(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { created.send(playlistRepository.create(name)) }
    }
}
