package app.tictune.ui.common

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val KEY_SELECTION = "selectedSongIds"

/**
 * Canciones marcadas en el modo selección de una pantalla: con alguna marcada, el modo está activo.
 * Vive en su [SavedStateHandle].
 */
class SongSelectionState(private val savedState: SavedStateHandle) {

    private val saved = savedState.getStateFlow(KEY_SELECTION, LongArray(0))

    val ids: Flow<Set<Long>> = saved.map { it.toSet() }

    val current: Set<Long> get() = saved.value.toSet()

    fun toggle(songId: Long) {
        val marked = current
        save(if (songId in marked) marked - songId else marked + songId)
    }

    fun selectAll(songIds: List<Long>) = save(songIds.toSet())

    /** Quita las marcadas que ya no están en la lista. */
    fun retain(songIds: List<Long>) = save(current intersect songIds.toSet())

    fun clear() = save(emptySet())

    private fun save(ids: Set<Long>) {
        savedState[KEY_SELECTION] = ids.toLongArray()
    }
}
