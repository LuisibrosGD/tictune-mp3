package app.tictune.ui.songmenu

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.PlaylistRepository
import app.tictune.core.model.Playlist
import app.tictune.core.model.Song
import app.tictune.ui.common.asUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SongMenuStep { OPTIONS, ADD_TO_PLAYLIST, NEW_PLAYLIST }

data class SongMenuUiState(
    /** Canción sobre la que actúa el menú; sin ella no se muestra nada. */
    val target: Song? = null,
    val step: SongMenuStep = SongMenuStep.OPTIONS,
    val playlists: List<Playlist> = emptyList(),
)

data class AddResult(val playlistName: String, val added: Boolean)

/** Menú por canción y hoja «Agregar a playlist» (P6). */
@HiltViewModel
class SongMenuViewModel @Inject constructor(
    private val playlistRepository: PlaylistRepository,
) : ViewModel() {

    private val menu = MutableStateFlow(SongMenuUiState())

    val uiState: StateFlow<SongMenuUiState> = combine(
        menu,
        playlistRepository.observePlaylists(),
    ) { state, playlists -> state.copy(playlists = playlists) }
        .asUiState(viewModelScope, SongMenuUiState())

    private val results = Channel<AddResult>(Channel.BUFFERED)
    val added: Flow<AddResult> = results.receiveAsFlow()

    fun open(song: Song) {
        menu.value = SongMenuUiState(target = song)
    }

    fun dismiss() {
        menu.value = SongMenuUiState()
    }

    fun showAddToPlaylist() {
        menu.update { it.copy(step = SongMenuStep.ADD_TO_PLAYLIST) }
    }

    fun showNewPlaylist() {
        menu.update { it.copy(step = SongMenuStep.NEW_PLAYLIST) }
    }

    fun addTo(playlistId: Long, playlistName: String) {
        val song = menu.value.target ?: return
        dismiss()
        viewModelScope.launch {
            val count = playlistRepository.addSongs(playlistId, listOf(song.id))
            results.send(AddResult(playlistName, added = count > 0))
        }
    }

    /** Crea la playlist y mete la canción en un solo paso (CA-6.3). */
    fun createAndAdd(name: String) {
        val song = menu.value.target ?: return
        if (name.isBlank()) return
        dismiss()
        viewModelScope.launch {
            val id = playlistRepository.create(name)
            playlistRepository.addSongs(id, listOf(song.id))
            results.send(AddResult(name.trim(), added = true))
        }
    }
}
