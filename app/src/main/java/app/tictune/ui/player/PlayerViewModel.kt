package app.tictune.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.PlayerController
import app.tictune.core.contract.SettingsRepository
import app.tictune.core.contract.TimeAnnouncer
import app.tictune.core.model.RepeatMode
import app.tictune.core.model.Song
import app.tictune.ui.common.AnnouncerIndicator
import app.tictune.ui.common.announcerIndicators
import app.tictune.ui.common.asUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine

sealed interface PlayerUiState {
    /** Sin canción: aún se conecta con el servicio o la cola se vació. */
    data object Empty : PlayerUiState
    data class Content(
        val song: Song,
        val isPlaying: Boolean,
        val positionMs: Long,
        val durationMs: Long,
        val shuffleEnabled: Boolean,
        val repeatMode: RepeatMode,
        val indicator: AnnouncerIndicator,
    ) : PlayerUiState
}

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playerController: PlayerController,
    timeAnnouncer: TimeAnnouncer,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    val uiState: StateFlow<PlayerUiState> = combine(
        playerController.playbackState,
        announcerIndicators(settingsRepository.settings, timeAnnouncer.status),
    ) { playback, indicator ->
        val song = playback.currentSong
        if (song == null) {
            PlayerUiState.Empty
        } else {
            PlayerUiState.Content(
                song = song,
                isPlaying = playback.isPlaying,
                positionMs = playback.positionMs,
                durationMs = playback.durationMs,
                shuffleEnabled = playback.shuffleEnabled,
                repeatMode = playback.repeatMode,
                indicator = indicator,
            )
        }
    }.asUiState(viewModelScope, PlayerUiState.Empty)

    fun onTogglePlayPause() = playerController.togglePlayPause()

    fun onNext() = playerController.skipToNext()

    fun onPrevious() = playerController.skipToPrevious()

    fun onSeek(positionMs: Long) = playerController.seekTo(positionMs)

    fun onToggleShuffle() {
        playerController.setShuffleEnabled(!playerController.playbackState.value.shuffleEnabled)
    }

    /** Apagado → todo → una (SPEC §4.2, P9). */
    fun onCycleRepeat() {
        val next = when (playerController.playbackState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        playerController.setRepeatMode(next)
    }
}
