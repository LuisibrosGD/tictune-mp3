package app.tictune.ui.songmenu

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.PlaylistRepository
import app.tictune.core.model.Playlist
import app.tictune.core.model.Song
import app.tictune.ui.common.SongSelectionState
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
    /** Canciones sobre las que actúan el menú o la hoja; sin ellas no se muestra nada. */
    val targets: List<Song> = emptyList(),
    val step: SongMenuStep = SongMenuStep.OPTIONS,
    val playlists: List<Playlist> = emptyList(),
    /** Canciones marcadas en la lista; con alguna, la pantalla está en modo selección. */
    val selectedIds: Set<Long> = emptySet(),
)

/** De las [total] canciones pedidas entraron [added]; el resto ya estaba. */
data class AddResult(val playlistName: String, val added: Int, val total: Int)

/** Menú por canción, modo selección y hoja «Agregar a playlist» (P6). */
@HiltViewModel
class SongMenuViewModel @Inject constructor(
    private val playlistRepository: PlaylistRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val menu = MutableStateFlow(SongMenuUiState())
    private val selection = SongSelectionState(savedStateHandle)

    val uiState: StateFlow<SongMenuUiState> = combine(
        menu,
        playlistRepository.observePlaylists(),
        selection.ids,
    ) { state, playlists, selectedIds ->
        state.copy(playlists = playlists, selectedIds = selectedIds)
    }.asUiState(viewModelScope, SongMenuUiState())

    private val results = Channel<AddResult>(Channel.BUFFERED)
    val added: Flow<AddResult> = results.receiveAsFlow()

    fun open(song: Song) {
        menu.value = SongMenuUiState(targets = listOf(song))
    }

    fun toggleSelection(songId: Long) = selection.toggle(songId)

    fun selectAll(songIds: List<Long>) = selection.selectAll(songIds)

    fun retainSelection(songIds: List<Long>) = selection.retain(songIds)

    fun clearSelection() = selection.clear()

    /** Abre la hoja para las marcadas, en el orden en que se ven en [visible]. */
    fun addSelection(visible: List<Song>) {
        val marked = selection.current
        val chosen = visible.filter { it.id in marked }
        if (chosen.isEmpty()) return
        menu.value = SongMenuUiState(targets = chosen, step = SongMenuStep.ADD_TO_PLAYLIST)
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
        val songIds = takeTargets() ?: return
        viewModelScope.launch { add(playlistId, playlistName, songIds) }
    }

    /** Crea la playlist y mete las canciones en un solo paso (CA-6.3, CA-S.5). */
    fun createAndAdd(name: String) {
        if (name.isBlank()) return
        val songIds = takeTargets() ?: return
        viewModelScope.launch { add(playlistRepository.create(name), name.trim(), songIds) }
    }

    /** Los ids a agregar; cierra la hoja para que un doble toque no los agregue dos veces. */
    private fun takeTargets(): List<Long>? {
        val songIds = menu.value.targets.map { it.id }
        if (songIds.isEmpty()) return null
        dismiss()
        return songIds
    }

    private suspend fun add(playlistId: Long, playlistName: String, songIds: List<Long>) {
        val added = playlistRepository.addSongs(playlistId, songIds)
        selection.clear()
        results.send(AddResult(playlistName, added, total = songIds.size))
    }
}
