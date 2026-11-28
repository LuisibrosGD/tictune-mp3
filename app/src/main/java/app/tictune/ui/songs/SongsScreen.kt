package app.tictune.ui.songs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.R
import app.tictune.core.model.Song
import app.tictune.core.model.SongSort
import app.tictune.ui.components.EmptyLibraryState
import app.tictune.ui.components.LoadingState
import app.tictune.ui.components.SelectionTopBar
import app.tictune.ui.components.SongRow
import app.tictune.ui.components.SongSelection
import app.tictune.ui.components.TabTopBar
import app.tictune.ui.preview.PreviewData
import app.tictune.ui.preview.TicTunePreview
import app.tictune.ui.songmenu.SongDestinations
import app.tictune.ui.songmenu.SongMenuHost
import app.tictune.ui.songmenu.SongMenuViewModel
import app.tictune.ui.songmenu.songSelection

@Composable
fun SongsRoute(
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    destinations: SongDestinations,
    viewModel: SongsViewModel = hiltViewModel(),
    songMenu: SongMenuViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val songs = when (val current = state) {
        SongsUiState.Loading -> null
        is SongsUiState.Empty -> emptyList()
        is SongsUiState.Content -> current.songs
    }
    SongsScreen(
        state = state,
        onSearch = onSearch,
        onSettings = onSettings,
        onSortSelected = viewModel::onSortSelected,
        onSongClick = viewModel::onSongClick,
        onSongMenu = songMenu::open,
        onShuffleAll = viewModel::onShuffleAll,
        onRescan = viewModel::onRescan,
        selection = songSelection(songMenu, songs),
    )
    SongMenuHost(songMenu, destinations)
}

@Composable
fun SongsScreen(
    state: SongsUiState,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onSortSelected: (SongSort) -> Unit,
    onSongClick: (Long) -> Unit,
    onSongMenu: (Song) -> Unit,
    onShuffleAll: () -> Unit,
    onRescan: () -> Unit,
    selection: SongSelection = SongSelection(),
) {
    Scaffold(
        topBar = {
            if (selection.isActive) {
                SelectionTopBar((state as? SongsUiState.Content)?.songs.orEmpty(), selection)
            } else {
                TabTopBar(stringResource(R.string.tab_songs), onSearch, onSettings) {
                    val sort = when (state) {
                        SongsUiState.Loading -> null
                        is SongsUiState.Empty -> state.sort
                        is SongsUiState.Content -> state.sort
                    }
                    if (sort != null) SortButton(sort, onSortSelected)
                }
            }
        },
        floatingActionButton = {
            // Sin canciones no hay «Aleatorio todo» (CA-2.4), ni mientras se seleccionan.
            if (state is SongsUiState.Content && !selection.isActive) {
                FloatingActionButton(onClick = onShuffleAll) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.songs_shuffle_all),
                    )
                }
            }
        },
    ) { padding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(padding)
        when (state) {
            SongsUiState.Loading -> LoadingState(modifier, stringResource(R.string.library_loading))
            is SongsUiState.Empty -> EmptyLibraryState(onRescan, modifier)
            is SongsUiState.Content -> LazyColumn(
                modifier = modifier,
                // Hueco para que el botón flotante no tape la última fila.
                contentPadding = PaddingValues(bottom = 88.dp),
            ) {
                items(state.songs, key = Song::id) { song ->
                    SongRow(
                        song = song,
                        highlighted = song.id == state.currentSongId,
                        checked = selection.checked(song.id),
                        onClick = { selection.click(song.id, onSongClick) },
                        onLongClick = { selection.onToggle(song.id) },
                        onMenu = { onSongMenu(song) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SortButton(selected: SongSort, onSelected: (SongSort) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = stringResource(R.string.action_sort))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            SongSort.entries.forEach { sort ->
                DropdownMenuItem(
                    text = { Text(stringResource(sort.label)) },
                    onClick = {
                        expanded = false
                        onSelected(sort)
                    },
                    trailingIcon = {
                        if (sort == selected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.sort_selected),
                            )
                        }
                    },
                )
            }
        }
    }
}

private val SongSort.label: Int
    get() = when (this) {
        SongSort.TITLE -> R.string.sort_title
        SongSort.ARTIST -> R.string.sort_artist
        SongSort.DATE_ADDED -> R.string.sort_recent
    }

@PreviewLightDark
@Composable
private fun SongsPreview() = TicTunePreview {
    SongsScreen(
        state = SongsUiState.Content(PreviewData.songs, SongSort.TITLE, PreviewData.songs.first().id),
        onSearch = {}, onSettings = {}, onSortSelected = {}, onSongClick = {}, onSongMenu = {},
        onShuffleAll = {}, onRescan = {},
    )
}
