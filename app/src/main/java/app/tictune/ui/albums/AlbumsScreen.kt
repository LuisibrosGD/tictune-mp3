package app.tictune.ui.albums

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.R
import app.tictune.core.model.Album
import app.tictune.ui.common.ListUiState
import app.tictune.ui.components.AlbumCard
import app.tictune.ui.components.EmptyLibraryState
import app.tictune.ui.components.LoadingState
import app.tictune.ui.components.TabTopBar
import app.tictune.ui.preview.PreviewData
import app.tictune.ui.preview.TicTunePreview

@Composable
fun AlbumsRoute(
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onAlbum: (Long) -> Unit,
    viewModel: AlbumsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AlbumsScreen(state, onSearch, onSettings, onAlbum, viewModel::onRescan)
}

@Composable
fun AlbumsScreen(
    state: ListUiState<Album>,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onAlbum: (Long) -> Unit,
    onRescan: () -> Unit,
) {
    Scaffold(
        topBar = { TabTopBar(stringResource(R.string.tab_albums), onSearch, onSettings) },
    ) { padding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(padding)
        when (state) {
            ListUiState.Loading -> LoadingState(modifier, stringResource(R.string.library_loading))
            ListUiState.Empty -> EmptyLibraryState(onRescan, modifier)
            is ListUiState.Content -> LazyVerticalGrid(
                columns = GridCells.Adaptive(160.dp),
                modifier = modifier,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                // Con 8 dp caben las dos columnas del Figma en un teléfono de 360 dp.
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(state.items, key = Album::id) { album ->
                    AlbumCard(album, onClick = { onAlbum(album.id) })
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun AlbumsPreview() = TicTunePreview {
    AlbumsScreen(ListUiState.Content(PreviewData.albums), {}, {}, {}, {})
}
