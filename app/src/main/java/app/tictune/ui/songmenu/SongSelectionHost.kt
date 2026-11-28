package app.tictune.ui.songmenu

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.core.model.Song
import app.tictune.ui.components.SongSelection

/**
 * El modo selección de una pantalla con canciones. [songs] es su lista, o `null` mientras carga:
 * lo que deja de estar en ella sale de la selección. Al irse de la pantalla se descarta (CA-S.6).
 */
@Composable
fun songSelection(viewModel: SongMenuViewModel, songs: List<Song>?): SongSelection {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel, songs) {
        if (songs != null) viewModel.retainSelection(songs.map { it.id })
    }
    val activity = LocalActivity.current
    DisposableEffect(viewModel) {
        onDispose {
            // Rotar también deshace la pantalla, pero no es irse de ella.
            if (activity?.isChangingConfigurations != true) viewModel.clearSelection()
        }
    }
    return SongSelection(
        ids = state.selectedIds,
        onToggle = viewModel::toggleSelection,
        onSelectAll = viewModel::selectAll,
        onClear = viewModel::clearSelection,
        onAddToPlaylist = viewModel::addSelection,
    )
}
