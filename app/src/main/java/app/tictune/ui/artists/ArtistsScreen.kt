package app.tictune.ui.artists

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.R
import app.tictune.core.model.Artist
import app.tictune.ui.common.ListUiState
import app.tictune.ui.components.ArtistRow
import app.tictune.ui.components.EmptyLibraryState
import app.tictune.ui.components.LoadingState
import app.tictune.ui.components.TabTopBar
import app.tictune.ui.preview.PreviewData
import app.tictune.ui.preview.TicTunePreview

@Composable
fun ArtistsRoute(
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onArtist: (Long) -> Unit,
    viewModel: ArtistsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ArtistsScreen(state, onSearch, onSettings, onArtist, viewModel::onRescan)
}

@Composable
fun ArtistsScreen(
    state: ListUiState<Artist>,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onArtist: (Long) -> Unit,
    onRescan: () -> Unit,
) {
    Scaffold(
        topBar = { TabTopBar(stringResource(R.string.tab_artists), onSearch, onSettings) },
    ) { padding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(padding)
        when (state) {
            ListUiState.Loading -> LoadingState(modifier, stringResource(R.string.library_loading))
            ListUiState.Empty -> EmptyLibraryState(onRescan, modifier)
            is ListUiState.Content -> LazyColumn(modifier) {
                items(state.items, key = Artist::id) { artist ->
                    ArtistRow(artist, onClick = { onArtist(artist.id) })
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun ArtistsPreview() = TicTunePreview {
    ArtistsScreen(ListUiState.Content(PreviewData.artists), {}, {}, {}, {})
}
