package app.tictune.ui.playlists

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.R
import app.tictune.core.model.QueueSource
import app.tictune.core.model.Song
import app.tictune.ui.common.sourceName
import app.tictune.ui.components.BackTopBar
import app.tictune.ui.components.SongRow
import app.tictune.ui.songmenu.SongDestinations
import app.tictune.ui.songmenu.SongMenuHost
import app.tictune.ui.songmenu.SongMenuViewModel

@Composable
fun SmartListRoute(
    onBack: () -> Unit,
    destinations: SongDestinations,
    viewModel: SmartListViewModel = hiltViewModel(),
    songMenu: SongMenuViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        topBar = { BackTopBar(sourceName(QueueSource(state.kind)), onBack) },
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (state.songs.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.smart_list_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                    )
                }
            }
            items(state.songs, key = Song::id) { song ->
                SongRow(
                    song = song,
                    highlighted = song.id == state.currentSongId,
                    onClick = { viewModel.onSongClick(song.id) },
                    onMenu = { songMenu.open(song) },
                )
            }
        }
    }
    SongMenuHost(songMenu, destinations)
}
