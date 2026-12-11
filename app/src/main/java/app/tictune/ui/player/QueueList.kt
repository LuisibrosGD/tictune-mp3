package app.tictune.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.tictune.core.model.QueueEntry
import app.tictune.ui.components.Artwork
import app.tictune.ui.components.MediaRow
import app.tictune.ui.components.SwipeToRemove
import app.tictune.ui.components.dragHandle
import app.tictune.ui.components.rememberReorderState
import app.tictune.ui.components.reorderableItem

/** La cola en orden de reproducción: tocar salta, el asa reordena y deslizar quita. */
@Composable
fun QueueList(
    queue: List<QueueEntry>,
    currentIndex: Int,
    onPlayAt: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Se abre a la altura de la canción que suena.
    val listState = rememberLazyListState(currentIndex.coerceAtLeast(0))
    val reorder = rememberReorderState(listState, queue, QueueEntry::entryId) { key, toIndex ->
        val from = queue.indexOfFirst { it.entryId == key }
        if (from >= 0) onMove(from, toIndex)
    }
    LazyColumn(modifier = modifier, state = listState) {
        items(reorder.items, key = QueueEntry::entryId) { entry ->
            val index = queue.indexOfFirst { it.entryId == entry.entryId }
            SwipeToRemove(
                onRemove = { onRemove(index) },
                modifier = Modifier.reorderableItem(this, reorder, entry.entryId),
            ) {
                MediaRow(
                    title = entry.song.title,
                    subtitle = entry.song.artist,
                    highlighted = index == currentIndex,
                    startPadding = 0.dp,
                    onClick = { onPlayAt(index) },
                    leading = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .dragHandle(reorder, entry.entryId, entry.song.title),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.DragIndicator, contentDescription = null)
                            }
                            Artwork(entry.song.artworkUri, Modifier.size(40.dp))
                        }
                    },
                )
            }
        }
    }
}
