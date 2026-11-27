package app.tictune.player.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.core.contract.PlayerController
import app.tictune.core.model.PlaybackState
import app.tictune.core.model.QueueEntry
import app.tictune.core.model.RepeatMode
import app.tictune.core.model.Song
import java.util.Locale

/** Debug-only screen to drive [PlayerController] by hand while the real UI does not exist. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerDebugScreen(
    player: PlayerController,
    songs: List<Song>,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
) {
    val state by player.playbackState.collectAsStateWithLifecycle()
    val queue by player.queue.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        NowPlaying(player, state)
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            listOf("Canciones (${songs.size})", "Cola (${queue.size})").forEachIndexed { index, title ->
                Tab(selected = selectedTab == index, onClick = { selectedTab = index }, text = { Text(title) })
            }
        }
        if (selectedTab == 0) {
            if (!hasPermission) {
                Button(onClick = onRequestPermission, modifier = Modifier.padding(16.dp)) {
                    Text("Dar permiso de música")
                }
            }
            SongList(player, songs)
        } else {
            QueueList(player, queue, state.currentIndex)
        }
    }
}

@Composable
private fun NowPlaying(player: PlayerController, state: PlaybackState) {
    // While the thumb is dragged it shows its own value; the seek happens on release.
    var draggedPosition by remember { mutableStateOf<Float?>(null) }
    val duration = state.durationMs.coerceAtLeast(0L)
    val position = draggedPosition ?: state.positionMs.coerceIn(0L, duration).toFloat()

    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = state.currentSong?.title ?: "Nada en reproducción",
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = state.currentSong?.artist.orEmpty() + if (state.isBuffering) " · cargando…" else "",
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Slider(
            value = position,
            onValueChange = { draggedPosition = it },
            onValueChangeFinished = {
                draggedPosition?.let { player.seekTo(it.toLong()) }
                draggedPosition = null
            },
            valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
            enabled = state.currentSong != null,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(position.toLong()), style = MaterialTheme.typography.labelSmall)
            Text(formatDuration(duration), style = MaterialTheme.typography.labelSmall)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            IconButton(onClick = player::skipToPrevious) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Anterior")
            }
            IconButton(onClick = player::togglePlayPause) {
                if (state.isPlaying) {
                    Icon(Icons.Rounded.Pause, contentDescription = "Pausa")
                } else {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Reproducir")
                }
            }
            IconButton(onClick = player::skipToNext) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Siguiente")
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            OutlinedButton(onClick = { player.setShuffleEnabled(!state.shuffleEnabled) }) {
                Text(if (state.shuffleEnabled) "Aleatorio: sí" else "Aleatorio: no")
            }
            OutlinedButton(onClick = { player.setRepeatMode(state.repeatMode.next()) }) {
                Text("Repetir: ${state.repeatMode.label()}")
            }
        }
    }
}

@Composable
private fun SongList(player: PlayerController, songs: List<Song>) {
    OutlinedButton(
        onClick = { player.playSongs(songs, shuffle = true) },
        enabled = songs.isNotEmpty(),
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        Text("Aleatorio todo")
    }
    LazyColumn(Modifier.fillMaxSize()) {
        itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { player.playSongs(songs, startIndex = index) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${song.artist} · ${formatDuration(song.durationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun QueueList(player: PlayerController, queue: List<QueueEntry>, currentIndex: Int) {
    LazyColumn(Modifier.fillMaxSize()) {
        itemsIndexed(queue, key = { _, entry -> entry.entryId }) { index, entry ->
            val isCurrent = index == currentIndex
            val title = entry.song.title
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (isCurrent) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                    ),
            ) {
                Column(
                    Modifier
                        .weight(1f)
                        .clickable { player.skipToQueueIndex(index) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text("${index + 1}. $title", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (isCurrent) "Sonando · ${entry.song.artist}" else entry.song.artist,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { player.moveQueueItem(index, index - 1) }, enabled = index > 0) {
                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Subir $title")
                }
                IconButton(onClick = { player.moveQueueItem(index, index + 1) }, enabled = index < queue.lastIndex) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Bajar $title")
                }
                IconButton(onClick = { player.removeQueueItem(index) }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Quitar $title")
                }
            }
        }
    }
}

private fun RepeatMode.next(): RepeatMode = when (this) {
    RepeatMode.OFF -> RepeatMode.ALL
    RepeatMode.ALL -> RepeatMode.ONE
    RepeatMode.ONE -> RepeatMode.OFF
}

private fun RepeatMode.label(): String = when (this) {
    RepeatMode.OFF -> "apagado"
    RepeatMode.ALL -> "todo"
    RepeatMode.ONE -> "una"
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    return String.format(Locale.ROOT, "%d:%02d", totalSeconds / 60, totalSeconds % 60)
}
