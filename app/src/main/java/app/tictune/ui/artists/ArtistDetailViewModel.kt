package app.tictune.ui.artists

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.LibraryRepository
import app.tictune.core.contract.PlayerController
import app.tictune.core.model.Album
import app.tictune.core.model.Artist
import app.tictune.core.model.QueueSource
import app.tictune.core.model.Song
import app.tictune.core.model.SourceKind
import app.tictune.ui.common.asUiState
import app.tictune.ui.common.currentSongId
import app.tictune.ui.common.playFrom
import app.tictune.ui.navigation.ArtistDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine

sealed interface ArtistDetailUiState {
    data object Loading : ArtistDetailUiState
    data object Gone : ArtistDetailUiState
    data class Content(
        val artist: Artist,
        val albums: List<Album>,
        val songs: List<Song>,
        val currentSongId: Long?,
    ) : ArtistDetailUiState
}

@HiltViewModel
class ArtistDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    libraryRepository: LibraryRepository,
    private val playerController: PlayerController,
) : ViewModel() {

    private val artistId: Long = checkNotNull(savedStateHandle[ArtistDetail::artistId.name])

    val uiState: StateFlow<ArtistDetailUiState> = combine(
        libraryRepository.observeArtist(artistId),
        libraryRepository.observeArtistAlbums(artistId),
        libraryRepository.observeArtistSongs(artistId),
        playerController.currentSongId(),
    ) { artist, albums, songs, currentSongId ->
        if (artist == null) {
            ArtistDetailUiState.Gone
        } else {
            ArtistDetailUiState.Content(artist, albums, songs, currentSongId)
        }
    }.asUiState(viewModelScope, ArtistDetailUiState.Loading)

    private val source: QueueSource?
        get() = (uiState.value as? ArtistDetailUiState.Content)?.let { QueueSource(SourceKind.ARTIST, it.artist.name) }

    private val songs: List<Song>
        get() = (uiState.value as? ArtistDetailUiState.Content)?.songs.orEmpty()

    fun onShuffle() {
        val queue = songs
        if (queue.isNotEmpty()) playerController.playSongs(queue, shuffle = true, source = source)
    }

    fun onSongClick(songId: Long) {
        playerController.playFrom(songs, songId, source)
    }
}
