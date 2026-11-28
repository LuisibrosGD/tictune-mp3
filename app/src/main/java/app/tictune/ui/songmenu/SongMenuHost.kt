package app.tictune.ui.songmenu

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistRemove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.R
import app.tictune.core.model.Song
import app.tictune.ui.common.CollectEvents
import app.tictune.ui.common.LocalMessages
import app.tictune.ui.components.Artwork
import app.tictune.ui.components.NewPlaylistRow
import app.tictune.ui.components.PlaylistNameDialog
import app.tictune.ui.components.PlaylistRow
import app.tictune.ui.components.SheetOption

/** Destinos a los que salta el menú por canción. */
data class SongDestinations(
    val onAlbum: (Long) -> Unit,
    val onArtist: (Long) -> Unit,
)

/**
 * Menú por canción, hoja «Agregar a playlist» y diálogo de nueva playlist. Cada pantalla con
 * canciones lo incluye una vez y lo abre con [SongMenuViewModel.open].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongMenuHost(
    viewModel: SongMenuViewModel,
    destinations: SongDestinations,
    onRemoveFromPlaylist: ((Song) -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messages = LocalMessages.current
    val resources = LocalResources.current

    CollectEvents(viewModel.added) { messages.show(resources.addedMessage(it)) }

    // Las opciones son de una sola canción; la hoja y el diálogo valen para varias.
    val song = state.targets.firstOrNull() ?: return
    when (state.step) {
        SongMenuStep.OPTIONS -> ModalBottomSheet(onDismissRequest = viewModel::dismiss) {
            SongOptions(
                song = song,
                onAddToPlaylist = viewModel::showAddToPlaylist,
                onAlbum = {
                    viewModel.dismiss()
                    destinations.onAlbum(song.albumId)
                },
                onArtist = {
                    viewModel.dismiss()
                    destinations.onArtist(song.artistId)
                },
                onRemoveFromPlaylist = onRemoveFromPlaylist?.let { remove ->
                    {
                        viewModel.dismiss()
                        remove(song)
                    }
                },
            )
        }

        SongMenuStep.ADD_TO_PLAYLIST -> ModalBottomSheet(onDismissRequest = viewModel::dismiss) {
            Text(
                text = stringResource(R.string.song_menu_add_to_playlist),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            )
            LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                item { NewPlaylistRow(onClick = viewModel::showNewPlaylist) }
                items(state.playlists, key = { it.id }) { playlist ->
                    PlaylistRow(
                        playlist = playlist,
                        onClick = { viewModel.addTo(playlist.id, playlist.name) },
                    )
                }
            }
        }

        SongMenuStep.NEW_PLAYLIST -> PlaylistNameDialog(
            title = stringResource(R.string.playlists_new),
            confirmLabel = stringResource(R.string.action_create),
            onConfirm = viewModel::createAndAdd,
            onDismiss = viewModel::dismiss,
        )
    }
}

/** Con una canción, los textos de siempre; con varias, cuántas entraron y cuántas no (CA-S.4). */
private fun Resources.addedMessage(result: AddResult): String {
    val (playlist, added, total) = result
    if (total == 1) {
        val text = if (added > 0) R.string.playlist_added else R.string.playlist_already_there
        return getString(text, playlist)
    }
    if (added == 0) return getString(R.string.playlist_all_already_there, playlist)
    val message = getQuantityString(R.plurals.playlist_added_count, added, added, playlist)
    val repeated = total - added
    if (repeated == 0) return message
    return getString(
        R.string.playlist_added_with_repeated,
        message,
        getQuantityString(R.plurals.playlist_repeated_count, repeated, repeated),
    )
}

@Composable
private fun SongOptions(
    song: Song,
    onAddToPlaylist: () -> Unit,
    onAlbum: () -> Unit,
    onArtist: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)?,
) {
    Column(Modifier.padding(bottom = 16.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Artwork(song.artworkUri, Modifier.size(40.dp), cornerRadius = 6.dp)
            Column {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        SheetOption(
            icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
            label = stringResource(R.string.song_menu_add_to_playlist),
            onClick = onAddToPlaylist,
        )
        SheetOption(Icons.Rounded.Album, stringResource(R.string.song_menu_go_to_album), onAlbum)
        SheetOption(Icons.Rounded.Person, stringResource(R.string.song_menu_go_to_artist), onArtist)
        if (onRemoveFromPlaylist != null) {
            SheetOption(
                icon = Icons.Rounded.PlaylistRemove,
                label = stringResource(R.string.song_menu_remove_from_playlist),
                onClick = onRemoveFromPlaylist,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
