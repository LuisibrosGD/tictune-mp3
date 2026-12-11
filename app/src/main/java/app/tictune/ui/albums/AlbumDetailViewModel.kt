package app.tictune.ui.albums

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.LibraryRepository
import app.tictune.core.contract.PlayerController
import app.tictune.core.model.Album
import app.tictune.core.model.QueueSource
import app.tictune.core.model.Song
import app.tictune.core.model.SourceKind
import app.tictune.ui.common.asUiState
import app.tictune.ui.common.currentSongId
import app.tictune.ui.common.playFrom
import app.tictune.ui.navigation.AlbumDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine

sealed interface AlbumDetailUiState {
    data object Loading : AlbumDetailUiState

    /** El álbum ya no existe: se vuelve atrás (CA-3.4). */
    data object Gone : AlbumDetailUiState
    data class Content(
        val album: Album,
        val songs: List<Song>,
        val currentSongId: Long?,
    ) : AlbumDetailUiState
}

@HiltViewModel
class AlbumDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    libraryRepository: LibraryRepository,
    private val playerController: PlayerController,
) : ViewModel() {

    private val albumId: Long = checkNotNull(savedStateHandle[AlbumDetail::albumId.name])

    val uiState: StateFlow<AlbumDetailUiState> = combine(
        libraryRepository.observeAlbum(albumId),
        libraryRepository.observeAlbumSongs(albumId),
        playerController.currentSongId(),
    ) { album, songs, currentSongId ->
        if (album == null) {
            AlbumDetailUiState.Gone
        } else {
            AlbumDetailUiState.Content(album, songs, currentSongId)
        }
    }.asUiState(viewModelScope, AlbumDetailUiState.Loading)

    private val source: QueueSource?
        get() = (uiState.value as? AlbumDetailUiState.Content)?.let { QueueSource(SourceKind.ALBUM, it.album.title) }

    private val songs: List<Song>
        get() = (uiState.value as? AlbumDetailUiState.Content)?.songs.orEmpty()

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
}
