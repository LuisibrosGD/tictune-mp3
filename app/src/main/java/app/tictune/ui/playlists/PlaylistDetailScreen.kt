package app.tictune.ui.playlists

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.R
import app.tictune.core.model.Song
import app.tictune.ui.common.CollectEvents
import app.tictune.ui.common.LocalMessages
import app.tictune.ui.common.UpdatedDay
import app.tictune.ui.components.Artwork
import app.tictune.ui.components.BackTopBar
import app.tictune.ui.components.DeletePlaylistDialog
import app.tictune.ui.components.LoadingState
import app.tictune.ui.components.MediaRow
import app.tictune.ui.components.PlayButtons
import app.tictune.ui.components.PlaylistArtwork
import app.tictune.ui.components.PlaylistNameDialog
import app.tictune.ui.components.SongRow
import app.tictune.ui.components.SwipeToRemove
import app.tictune.ui.components.dragHandle
import app.tictune.ui.components.rememberReorderState
import app.tictune.ui.components.reorderableItem
import app.tictune.ui.preview.PreviewData
import app.tictune.ui.preview.TicTunePreview
import app.tictune.ui.songmenu.SongDestinations
import app.tictune.ui.songmenu.SongMenuHost
import app.tictune.ui.songmenu.SongMenuViewModel
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Acciones de P5 que la pantalla envía a su ViewModel. */
data class PlaylistDetailActions(
    val onPlay: () -> Unit = {},
    val onShuffle: () -> Unit = {},
    val onSongClick: (Long) -> Unit = {},
    val onSongMenu: (Song) -> Unit = {},
    val onEditingChange: (Boolean) -> Unit = {},
    val onRename: (String) -> Unit = {},
    val onDelete: () -> Unit = {},
    val onMove: (songId: Long, toIndex: Int) -> Unit = { _, _ -> },
    val onRemove: (Long) -> Unit = {},
)

@Composable
fun PlaylistDetailRoute(
    onBack: () -> Unit,
    destinations: SongDestinations,
    viewModel: PlaylistDetailViewModel = hiltViewModel(),
    songMenu: SongMenuViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messages = LocalMessages.current
    val removedText = stringResource(R.string.playlist_song_removed)
    val undoText = stringResource(R.string.playlist_undo)

    CollectEvents(viewModel.removedSongs) { removed ->
        if (messages.showWithAction(removedText, undoText)) viewModel.onUndoRemove(removed)
    }
    if (state == PlaylistDetailUiState.Gone) {
        LaunchedEffect(Unit) { onBack() }
    }
    PlaylistDetailScreen(
        state = state,
        onBack = onBack,
        actions = PlaylistDetailActions(
            onPlay = viewModel::onPlay,
            onShuffle = viewModel::onShuffle,
            onSongClick = viewModel::onSongClick,
            onSongMenu = songMenu::open,
            onEditingChange = viewModel::onEditingChange,
            onRename = viewModel::onRename,
            onDelete = viewModel::onDelete,
            onMove = viewModel::onMove,
            onRemove = viewModel::onRemove,
        ),
    )
    SongMenuHost(songMenu, destinations, onRemoveFromPlaylist = { viewModel.onRemove(it.id) })
}

@Composable
fun PlaylistDetailScreen(
    state: PlaylistDetailUiState,
    onBack: () -> Unit,
    actions: PlaylistDetailActions,
) {
    val content = state as? PlaylistDetailUiState.Content
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = content?.isEditing == true) { actions.onEditingChange(false) }

    Scaffold(
        topBar = {
            BackTopBar(content?.playlist?.name.orEmpty(), onBack) {
                if (content == null) return@BackTopBar
                if (content.isEditing) {
                    TextButton(onClick = { actions.onEditingChange(false) }) {
                        Text(stringResource(R.string.playlist_done))
                    }
                } else {
                    TextButton(onClick = { actions.onEditingChange(true) }) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.playlist_edit))
                    }
                    PlaylistMenu(onRename = { renaming = true }, onDelete = { deleting = true })
                }
            }
        },
    ) { padding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(padding)
        if (content == null) {
            LoadingState(modifier)
        } else {
            PlaylistSongs(content, actions, modifier)
        }
    }

    if (content != null && renaming) {
        PlaylistNameDialog(
            title = stringResource(R.string.playlist_rename_title),
            confirmLabel = stringResource(R.string.action_save),
            initialName = content.playlist.name,
            onConfirm = {
                renaming = false
                actions.onRename(it)
            },
            onDismiss = { renaming = false },
        )
    }
    if (content != null && deleting) {
        DeletePlaylistDialog(
            name = content.playlist.name,
            onConfirm = {
                deleting = false
                actions.onDelete()
            },
            onDismiss = { deleting = false },
        )
    }
}

@Composable
private fun PlaylistSongs(
    content: PlaylistDetailUiState.Content,
    actions: PlaylistDetailActions,
    modifier: Modifier,
) {
    val listState = rememberLazyListState()
    val reorder = rememberReorderState(listState, content.songs, Song::id) { key, toIndex ->
        actions.onMove(key as Long, toIndex)
    }
    LazyColumn(modifier = modifier, state = listState, contentPadding = PaddingValues(bottom = 16.dp)) {
        item(key = "header") { PlaylistHeader(content) }
        item(key = "actions") {
            PlayButtons(
                onPlay = actions.onPlay,
                onShuffle = actions.onShuffle,
                enabled = content.songs.isNotEmpty(),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
        if (content.songs.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = stringResource(R.string.playlist_empty),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                )
            }
        }
        items(reorder.items, key = Song::id) { song ->
            val highlighted = song.id == content.currentSongId
            if (content.isEditing) {
                SwipeToRemove(
                    onRemove = { actions.onRemove(song.id) },
                    modifier = Modifier
                        .reorderableItem(this, reorder, song.id)
                        .padding(horizontal = 16.dp),
                ) {
                    MediaRow(
                        title = song.title,
                        subtitle = song.artist,
                        highlighted = highlighted,
                        startPadding = 0.dp,
                        onClick = { actions.onSongClick(song.id) },
                        leading = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .dragHandle(reorder, song.id, song.title),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.DragIndicator, contentDescription = null)
                                }
                                Artwork(song.artworkUri, Modifier.size(40.dp))
                            }
                        },
                    )
                }
            } else {
                SongRow(
                    song = song,
                    subtitle = song.artist,
                    showDuration = false,
                    highlighted = highlighted,
                    onClick = { actions.onSongClick(song.id) },
                    onMenu = { actions.onSongMenu(song) },
                    modifier = Modifier
                        .animateItem()
                        .padding(horizontal = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun PlaylistHeader(content: PlaylistDetailUiState.Content) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlaylistArtwork(Modifier.size(112.dp), cornerRadius = 12.dp)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val count = content.songs.size
            Text(
                text = pluralStringResource(R.plurals.song_count, count, count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = updatedText(content.updated),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun updatedText(updated: UpdatedDay): String = when (updated) {
    UpdatedDay.Today -> stringResource(R.string.playlist_updated_today)
    UpdatedDay.Yesterday -> stringResource(R.string.playlist_updated_yesterday)
    is UpdatedDay.On -> stringResource(R.string.playlist_updated_on, updated.date.format(dateFormat))
}

private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es"))

@Composable
private fun PlaylistMenu(onRename: () -> Unit, onDelete: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.action_more))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.playlist_rename)) },
                onClick = {
                    expanded = false
                    onRename()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.playlist_delete)) },
                onClick = {
                    expanded = false
                    onDelete()
                },
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun PlaylistDetailEditingPreview() = TicTunePreview {
    PlaylistDetailScreen(
        state = PlaylistDetailUiState.Content(
            playlist = PreviewData.playlists.first(),
            songs = PreviewData.songs.take(5),
            currentSongId = null,
            isEditing = true,
            updated = UpdatedDay.Today,
        ),
        onBack = {},
        actions = PlaylistDetailActions(),
    )
}
