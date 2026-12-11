package app.tictune.ui.playlists

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.LibraryRepository
import app.tictune.core.contract.PlayerController
import app.tictune.core.model.QueueSource
import app.tictune.core.model.Song
import app.tictune.core.model.SongSort
import app.tictune.core.model.SourceKind
import app.tictune.player.PlayHistory
import app.tictune.ui.common.asUiState
import app.tictune.ui.common.currentSongId
import app.tictune.ui.common.playFrom
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine

data class SmartListUiState(
    val kind: SourceKind,
    val songs: List<Song> = emptyList(),
    val currentSongId: Long? = null,
)

/** «Más escuchadas» y «Recientes»: se arman solas con el historial. */
@HiltViewModel
class SmartListViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    playHistory: PlayHistory,
    libraryRepository: LibraryRepository,
    private val playerController: PlayerController,
) : ViewModel() {

    private val kind = SourceKind.entries
        .firstOrNull { it.name == savedStateHandle.get<String>("kind") }
        ?: SourceKind.MOST_PLAYED

    val uiState: StateFlow<SmartListUiState> = combine(
        if (kind == SourceKind.RECENT) playHistory.recent else playHistory.mostPlayed,
        libraryRepository.observeSongs(SongSort.TITLE),
        playerController.currentSongId(),
    ) { ids, songs, currentSongId ->
        val byId = songs.associateBy { it.id }
        // Las borradas o de carpetas excluidas no están en la biblioteca: se omiten.
        SmartListUiState(kind, ids.mapNotNull(byId::get), currentSongId)
    }.asUiState(viewModelScope, SmartListUiState(kind))

    fun onSongClick(songId: Long) {
        playerController.playFrom(uiState.value.songs, songId, QueueSource(kind))
    }
}
