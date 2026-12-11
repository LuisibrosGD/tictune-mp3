package app.tictune.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.PlayerController
import app.tictune.core.model.Song
import app.tictune.ui.common.asUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map

sealed interface MiniPlayerUiState {
    data object Hidden : MiniPlayerUiState
    data class Visible(
        val song: Song,
        val isPlaying: Boolean,
        /** Avance entre 0 y 1. */
        val progress: Float,
    ) : MiniPlayerUiState
}

@HiltViewModel
class MiniPlayerViewModel @Inject constructor(
    private val playerController: PlayerController,
) : ViewModel() {

    val uiState: StateFlow<MiniPlayerUiState> = playerController.playbackState
        .map { playback ->
            val song = playback.currentSong
            if (song == null) {
                MiniPlayerUiState.Hidden
            } else {
                MiniPlayerUiState.Visible(
                    song = song,
                    isPlaying = playback.isPlaying,
                    progress = if (playback.durationMs > 0) {
                        (playback.positionMs.toFloat() / playback.durationMs).coerceIn(0f, 1f)
                    } else {
                        0f
                    },
                )
            }
        }
        .asUiState(viewModelScope, MiniPlayerUiState.Hidden)

    fun onTogglePlayPause() = playerController.togglePlayPause()

    fun onNext() = playerController.skipToNext()

    fun onPrevious() = playerController.skipToPrevious()
}
