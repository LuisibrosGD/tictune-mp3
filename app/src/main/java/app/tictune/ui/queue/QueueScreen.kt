package app.tictune.ui.queue

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.R
import app.tictune.core.model.Song
import app.tictune.ui.components.Artwork
import app.tictune.ui.components.BackTopBar
import app.tictune.ui.components.LoadingState
import app.tictune.ui.components.MediaRow
import app.tictune.ui.components.SongMenuButton
import app.tictune.ui.components.SwipeToRemove
import app.tictune.ui.components.dragHandle
import app.tictune.ui.components.rememberReorderState
import app.tictune.ui.components.reorderableItem
import app.tictune.ui.preview.PreviewData
import app.tictune.ui.preview.TicTunePreview
import app.tictune.ui.songmenu.SongDestinations
import app.tictune.ui.songmenu.SongMenuHost
import app.tictune.ui.songmenu.SongMenuViewModel

@Composable
fun QueueRoute(
    onBack: () -> Unit,
    destinations: SongDestinations,
    viewModel: QueueViewModel = hiltViewModel(),
    songMenu: SongMenuViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var hadEntries by rememberSaveable { mutableStateOf(false) }
    val isEmpty = state == QueueUiState.Empty
    LaunchedEffect(isEmpty) {
        if (!isEmpty) hadEntries = true else if (hadEntries) onBack()
    }
    QueueScreen(
        state = state,
        onBack = onBack,
        onEntryClick = viewModel::onEntryClick,
        onSongMenu = songMenu::open,
        onMove = viewModel::onMove,
        onRemove = viewModel::onRemove,
    )
    SongMenuHost(songMenu, destinations)
}

@Composable
fun QueueScreen(
    state: QueueUiState,
    onBack: () -> Unit,
    onEntryClick: (String) -> Unit,
    onSongMenu: (Song) -> Unit,
    onMove: (entryId: String, toIndex: Int) -> Unit,
    onRemove: (String) -> Unit,
) {
    Scaffold(
        topBar = { BackTopBar(stringResource(R.string.player_queue), onBack) },
    ) { padding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(padding)
        if (state !is QueueUiState.Content) {
            LoadingState(modifier)
            return@Scaffold
        }
        // Se abre con la canción actual a la vista.
        val listState = rememberLazyListState(
            initialFirstVisibleItemIndex = (state.items.indexOfFirst { it.isCurrent } - 1).coerceAtLeast(0),
        )
        val reorder = rememberReorderState(listState, state.items, QueueItem::entryId) { key, toIndex ->
            onMove(key as String, toIndex)
        }
        LazyColumn(modifier = modifier, state = listState) {
            items(reorder.items, key = QueueItem::entryId) { item ->
                SwipeToRemove(
                    onRemove = { onRemove(item.entryId) },
                    modifier = Modifier.reorderableItem(this, reorder, item.entryId),
                ) {
                    MediaRow(
                        title = item.song.title,
                        subtitle = stringResource(R.string.song_subtitle, item.song.artist, item.song.album),
                        highlighted = item.isCurrent,
                        startPadding = 0.dp,
                        onClick = { onEntryClick(item.entryId) },
                        leading = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .dragHandle(reorder, item.entryId, item.song.title),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.DragIndicator, contentDescription = null)
                                }
                                Artwork(item.song.artworkUri, Modifier.size(48.dp))
                            }
                        },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (item.isCurrent) PlayingBadge()
                            SongMenuButton(item.song.title) { onSongMenu(item.song) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayingBadge() {
    Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(4.dp)) {
        Text(
            text = stringResource(R.string.queue_playing),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@PreviewLightDark
@Composable
private fun QueuePreview() = TicTunePreview {
    QueueScreen(
        state = QueueUiState.Content(
            PreviewData.songs.take(6).mapIndexed { index, song ->
                QueueItem("entry$index", song, isCurrent = index == 0)
            },
        ),
        onBack = {}, onEntryClick = {}, onSongMenu = {}, onMove = { _, _ -> }, onRemove = {},
    )
}
