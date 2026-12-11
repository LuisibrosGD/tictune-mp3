package app.tictune.ui.playlists

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.PlayerController
import app.tictune.core.contract.PlaylistRepository
import app.tictune.core.model.Playlist
import app.tictune.core.model.QueueSource
import app.tictune.core.model.Song
import app.tictune.core.model.SourceKind
import app.tictune.ui.common.UpdatedDay
import app.tictune.ui.common.asUiState
import app.tictune.ui.common.currentSongId
import app.tictune.ui.common.playFrom
import app.tictune.ui.common.updatedDay
import app.tictune.ui.navigation.PlaylistDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface PlaylistDetailUiState {
    data object Loading : PlaylistDetailUiState

    /** La playlist se eliminó: se vuelve a la lista (CA-5.5). */
    data object Gone : PlaylistDetailUiState
    data class Content(
        val playlist: Playlist,
        /** Las canciones visibles, en el orden guardado; su tamaño es el número que se muestra. */
        val songs: List<Song>,
        val currentSongId: Long?,
        val isEditing: Boolean,
        val updated: UpdatedDay,
    ) : PlaylistDetailUiState
}

/** Canción quitada y la posición visible que tenía, para «Deshacer». */
data class RemovedSong(val songId: Long, val index: Int)

@HiltViewModel
class PlaylistDetailViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val playlistRepository: PlaylistRepository,
    private val playerController: PlayerController,
    clock: Clock,
) : ViewModel() {

    private val playlistId: Long = checkNotNull(savedStateHandle[PlaylistDetail::playlistId.name])
    private val editing = savedStateHandle.getStateFlow(KEY_EDITING, false)

    val uiState: StateFlow<PlaylistDetailUiState> = combine(
        playlistRepository.observePlaylist(playlistId),
        playlistRepository.observePlaylistSongs(playlistId),
        playerController.currentSongId(),
        editing,
    ) { playlist, songs, currentSongId, isEditing ->
        if (playlist == null) {
            PlaylistDetailUiState.Gone
        } else {
            PlaylistDetailUiState.Content(
                playlist = playlist,
                songs = songs,
                currentSongId = currentSongId,
                isEditing = isEditing,
                updated = updatedDay(playlist.updatedAtEpochMs, clock),
            )
        }
    }.asUiState(viewModelScope, PlaylistDetailUiState.Loading)

    private val removed = Channel<RemovedSong>(Channel.BUFFERED)
    val removedSongs: Flow<RemovedSong> = removed.receiveAsFlow()

    private val source: QueueSource?
        get() = (uiState.value as? PlaylistDetailUiState.Content)?.let { QueueSource(SourceKind.PLAYLIST, it.playlist.name) }

    private val songs: List<Song>
        get() = (uiState.value as? PlaylistDetailUiState.Content)?.songs.orEmpty()

    fun onPlay() {
        val queue = songs
        if (queue.isNotEmpty()) playerController.playSongs(queue, source = source)
    }

    fun onShuffle() {
        val queue = songs
        if (queue.isNotEmpty()) playerController.playSongs(queue, shuffle = true, source = source)
    }

    fun onSongClick(songId: Long) {
        playerController.playFrom(songs, songId, source)
    }

    fun onEditingChange(isEditing: Boolean) {
        savedStateHandle[KEY_EDITING] = isEditing
    }

    fun onRename(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { playlistRepository.rename(playlistId, name) }
    }

    fun onDelete() {
        viewModelScope.launch { playlistRepository.delete(playlistId) }
    }

    /** Se llama una vez al soltar la fila, con las posiciones de la lista visible. */
    fun onMove(songId: Long, toIndex: Int) {
        val visible = songs
        val fromIndex = visible.indexOfFirst { it.id == songId }
        if (fromIndex < 0 || fromIndex == toIndex || toIndex !in visible.indices) return
        viewModelScope.launch { playlistRepository.moveSong(playlistId, fromIndex, toIndex) }
    }

    fun onRemove(songId: Long) {
        val index = songs.indexOfFirst { it.id == songId }
        if (index < 0) return
        viewModelScope.launch {
            playlistRepository.removeSong(playlistId, songId)
            removed.send(RemovedSong(songId, index))
        }
    }

    fun onUndoRemove(song: RemovedSong) {
        viewModelScope.launch { playlistRepository.insertSong(playlistId, song.songId, song.index) }
    }

    private companion object {
        const val KEY_EDITING = "editing"
    }
}
