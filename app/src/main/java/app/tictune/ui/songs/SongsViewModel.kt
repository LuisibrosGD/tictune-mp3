package app.tictune.ui.songs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.LibraryRepository
import app.tictune.core.contract.PlayerController
import app.tictune.core.contract.SettingsRepository
import app.tictune.core.model.QueueSource
import app.tictune.core.model.ScanState
import app.tictune.core.model.Song
import app.tictune.core.model.SongSort
import app.tictune.core.model.SourceKind
import app.tictune.ui.common.asUiState
import app.tictune.ui.common.currentSongId
import app.tictune.ui.common.playFrom
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

sealed interface SongsUiState {
    data object Loading : SongsUiState
    data class Empty(val sort: SongSort) : SongsUiState
    data class Content(
        val songs: List<Song>,
        val sort: SongSort,
        val currentSongId: Long?,
    ) : SongsUiState
}

@HiltViewModel
class SongsViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val settingsRepository: SettingsRepository,
    private val playerController: PlayerController,
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val sortedSongs = settingsRepository.settings
        .map { it.songSort }
        .distinctUntilChanged()
        .flatMapLatest { sort -> libraryRepository.observeSongs(sort).map { sort to it } }

    val uiState: StateFlow<SongsUiState> = combine(
        sortedSongs,
        libraryRepository.scanState,
        playerController.currentSongId(),
    ) { (sort, songs), scanState, currentSongId ->
        when {
            songs.isNotEmpty() -> SongsUiState.Content(songs, sort, currentSongId)
            scanState == ScanState.SCANNING -> SongsUiState.Loading
            else -> SongsUiState.Empty(sort)
        }
    }.asUiState(viewModelScope, SongsUiState.Loading)

    private val visibleSongs: List<Song>
        get() = (uiState.value as? SongsUiState.Content)?.songs.orEmpty()

    fun onSortSelected(sort: SongSort) {
        viewModelScope.launch { settingsRepository.setSongSort(sort) }
    }

    fun onSongClick(songId: Long) {
        playerController.playFrom(visibleSongs, songId, QueueSource(SourceKind.ALL_SONGS))
    }

    fun onShuffleAll() {
        val songs = visibleSongs
        if (songs.isNotEmpty()) playerController.playSongs(songs, shuffle = true, source = QueueSource(SourceKind.ALL_SONGS))
    }

    fun onRescan() {
        viewModelScope.launch { libraryRepository.rescan() }
    }
}
