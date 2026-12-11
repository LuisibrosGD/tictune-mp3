package app.tictune.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.PlayerController
import app.tictune.core.contract.PlaylistRepository
import app.tictune.core.model.Playlist
import app.tictune.core.model.QueueEntry
import app.tictune.core.model.QueueSource
import app.tictune.ui.common.asUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Playlist donde va el corazón. Es una playlist normal: se ve y se edita como las demás. */
const val FAVORITES_PLAYLIST = "Favoritas"

/** Lo que el reproductor muestra además de la canción: origen, cola y favorita. */
data class PlayerExtras(
    val source: QueueSource? = null,
    val queue: List<QueueEntry> = emptyList(),
    val currentIndex: Int = -1,
    val isFavorite: Boolean = false,
)

@HiltViewModel
class PlayerExtrasViewModel @Inject constructor(
    private val playerController: PlayerController,
    private val playlistRepository: PlaylistRepository,
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val favoriteIds = playlistRepository.observePlaylists()
        .map { playlists -> playlists.favorites()?.id }
        .distinctUntilChanged()
        .flatMapLatest { id ->
            if (id == null) {
                flowOf(emptySet())
            } else {
                playlistRepository.observePlaylistSongs(id).map { songs -> songs.map { it.id }.toSet() }
            }
        }

    val uiState: StateFlow<PlayerExtras> = combine(
        playerController.playbackState
            .map { Triple(it.source, it.currentIndex, it.currentSong?.id) }
            .distinctUntilChanged(),
        playerController.queue,
        favoriteIds,
    ) { (source, index, songId), queue, favorites ->
        PlayerExtras(source, queue, index, songId in favorites)
    }.asUiState(viewModelScope, PlayerExtras())

    fun onToggleFavorite() {
        val songId = playerController.playbackState.value.currentSong?.id ?: return
        viewModelScope.launch {
            val id = playlistRepository.observePlaylists().first().favorites()?.id
                ?: playlistRepository.create(FAVORITES_PLAYLIST)
            // addSongs devuelve 0 si ya estaba: entonces el toque la quita.
            if (playlistRepository.addSongs(id, listOf(songId)) == 0) {
                playlistRepository.removeSong(id, songId)
            }
        }
    }

    fun onPlayAt(index: Int) = playerController.skipToQueueIndex(index)

    fun onMove(fromIndex: Int, toIndex: Int) = playerController.moveQueueItem(fromIndex, toIndex)

    fun onRemove(index: Int) = playerController.removeQueueItem(index)

    private fun List<Playlist>.favorites(): Playlist? = firstOrNull { it.name == FAVORITES_PLAYLIST }
}
