package app.tictune.ui.common

import app.tictune.core.contract.PlayerController
import app.tictune.core.model.QueueSource
import app.tictune.core.model.ScanState
import app.tictune.core.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Estado de una lista completa: pestañas de Álbumes, Artistas y Playlists. */
sealed interface ListUiState<out T> {
    data object Loading : ListUiState<Nothing>
    data object Empty : ListUiState<Nothing>
    data class Content<T>(val items: List<T>) : ListUiState<T>
}

/** Una lista de la biblioteca vacía mientras se escanea todavía está cargando (SPEC §4.2, P2). */
fun <T> libraryListState(items: List<T>, scanState: ScanState): ListUiState<T> = when {
    items.isNotEmpty() -> ListUiState.Content(items)
    scanState == ScanState.SCANNING -> ListUiState.Loading
    else -> ListUiState.Empty
}

private const val STOP_TIMEOUT_MS = 5_000L

/** El único `StateFlow` de cada ViewModel (SPEC §3.1). */
fun <T> Flow<T>.asUiState(scope: CoroutineScope, initial: T): StateFlow<T> =
    stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initial)

/** Para resaltar en las listas la canción que está cargada en el reproductor. */
fun PlayerController.currentSongId(): Flow<Long?> =
    playbackState.map { it.currentSong?.id }.distinctUntilChanged()

/** Reproduce la lista visible desde la canción tocada (SPEC §4.1). Conserva el modo aleatorio. */
fun PlayerController.playFrom(songs: List<Song>, songId: Long, source: QueueSource? = null) {
    val index = songs.indexOfFirst { it.id == songId }
    if (index >= 0) playSongs(songs, startIndex = index, keepShuffle = true, source = source)
}
