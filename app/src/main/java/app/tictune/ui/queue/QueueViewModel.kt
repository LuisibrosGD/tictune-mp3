package app.tictune.ui.queue

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.PlayerController
import app.tictune.core.model.Song
import app.tictune.ui.common.asUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

data class QueueItem(val entryId: String, val song: Song, val isCurrent: Boolean)

sealed interface QueueUiState {
    data object Empty : QueueUiState
    data class Content(val items: List<QueueItem>) : QueueUiState
}

@HiltViewModel
class QueueViewModel @Inject constructor(
    private val playerController: PlayerController,
) : ViewModel() {

    val uiState: StateFlow<QueueUiState> = combine(
        playerController.queue,
        playerController.playbackState.map { it.currentIndex }.distinctUntilChanged(),
    ) { queue, currentIndex ->
        if (queue.isEmpty()) {
            QueueUiState.Empty
        } else {
            QueueUiState.Content(
                queue.mapIndexed { index, entry ->
                    QueueItem(entry.entryId, entry.song, isCurrent = index == currentIndex)
                },
            )
        }
    }.asUiState(viewModelScope, QueueUiState.Empty)

    fun onEntryClick(entryId: String) {
        indexOf(entryId)?.let(playerController::skipToQueueIndex)
    }

    /** Se llama una vez al soltar la fila. */
    fun onMove(entryId: String, toIndex: Int) {
        val fromIndex = indexOf(entryId) ?: return
        if (fromIndex != toIndex) playerController.moveQueueItem(fromIndex, toIndex)
    }

    fun onRemove(entryId: String) {
        indexOf(entryId)?.let(playerController::removeQueueItem)
    }

    /** La posición se busca en el momento: la cola puede haber cambiado desde que se dibujó. */
    private fun indexOf(entryId: String): Int? =
        playerController.queue.value.indexOfFirst { it.entryId == entryId }.takeIf { it >= 0 }
}
