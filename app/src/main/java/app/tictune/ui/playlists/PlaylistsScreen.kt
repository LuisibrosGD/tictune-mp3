package app.tictune.ui.playlists

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.R
import app.tictune.core.model.Playlist
import app.tictune.ui.common.CollectEvents
import app.tictune.ui.common.ListUiState
import app.tictune.ui.components.EmptyState
import app.tictune.ui.components.LoadingState
import app.tictune.ui.components.NewPlaylistRow
import app.tictune.ui.components.PlaylistNameDialog
import app.tictune.ui.components.PlaylistRow
import app.tictune.ui.components.TabTopBar
import app.tictune.ui.preview.PreviewData
import app.tictune.ui.preview.TicTunePreview

@Composable
fun PlaylistsRoute(
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onPlaylist: (Long) -> Unit,
    viewModel: PlaylistsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CollectEvents(viewModel.createdPlaylists) { onPlaylist(it) }
    PlaylistsScreen(state, onSearch, onSettings, onPlaylist, viewModel::onCreate)
}

@Composable
fun PlaylistsScreen(
    state: ListUiState<Playlist>,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onPlaylist: (Long) -> Unit,
    onCreate: (String) -> Unit,
) {
    var creating by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = { TabTopBar(stringResource(R.string.tab_playlists), onSearch, onSettings) },
    ) { padding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(padding)
        when (state) {
            ListUiState.Loading -> LoadingState(modifier)
            ListUiState.Empty -> EmptyState(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = stringResource(R.string.playlists_empty_title),
                body = stringResource(R.string.playlists_empty_body),
                actionLabel = stringResource(R.string.playlists_empty_create),
                actionIcon = Icons.Rounded.Add,
                onAction = { creating = true },
                modifier = modifier,
            )
            is ListUiState.Content -> LazyColumn(modifier) {
                item(key = "new") { NewPlaylistRow(onClick = { creating = true }) }
                items(state.items, key = Playlist::id) { playlist ->
                    PlaylistRow(playlist, onClick = { onPlaylist(playlist.id) })
                }
            }
        }
    }
    if (creating) {
        PlaylistNameDialog(
            title = stringResource(R.string.playlists_new),
            confirmLabel = stringResource(R.string.action_create),
            onConfirm = {
                creating = false
                onCreate(it)
            },
            onDismiss = { creating = false },
        )
    }
}

@PreviewLightDark
@Composable
private fun PlaylistsPreview() = TicTunePreview {
    PlaylistsScreen(ListUiState.Content(PreviewData.playlists), {}, {}, {}, {})
}
