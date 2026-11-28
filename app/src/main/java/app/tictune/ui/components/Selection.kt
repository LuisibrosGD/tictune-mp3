package app.tictune.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tictune.R
import app.tictune.core.model.Song

/** Modo selección de una pantalla con canciones: qué hay marcado y qué se puede hacer. */
data class SongSelection(
    val ids: Set<Long> = emptySet(),
    val onToggle: (Long) -> Unit = {},
    val onSelectAll: (List<Long>) -> Unit = {},
    val onClear: () -> Unit = {},
    /** Recibe la lista visible: las marcadas se agregan en ese orden. */
    val onAddToPlaylist: (List<Song>) -> Unit = {},
) {
    val isActive: Boolean get() = ids.isNotEmpty()

    /** `null` fuera del modo selección: la fila no es una casilla. */
    fun checked(songId: Long): Boolean? = if (isActive) songId in ids else null

    /** Un toque en una fila marca en el modo selección y hace lo de siempre fuera de él. */
    fun click(songId: Long, otherwise: (Long) -> Unit) {
        if (isActive) onToggle(songId) else otherwise(songId)
    }
}

/** Barra contextual que sustituye a la de la pantalla; Atrás sale del modo selección. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTopBar(songs: List<Song>, selection: SongSelection) {
    BackHandler(onBack = selection.onClear)
    val count = selection.ids.size
    TopAppBar(
        title = {
            Text(
                text = pluralStringResource(R.plurals.selected_count, count, count),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            IconButton(onClick = selection.onClear) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.selection_close))
            }
        },
        actions = {
            IconButton(onClick = { selection.onSelectAll(songs.map { it.id }) }) {
                Icon(
                    Icons.Rounded.SelectAll,
                    contentDescription = stringResource(R.string.selection_all),
                )
            }
            IconButton(onClick = { selection.onAddToPlaylist(songs) }) {
                Icon(
                    Icons.AutoMirrored.Rounded.PlaylistAdd,
                    contentDescription = stringResource(R.string.song_menu_add_to_playlist),
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    )
}

/**
 * Toque y pulsación larga de una fila (con su respuesta háptica). Con [checked] distinto de `null`,
 * la fila se anuncia como casilla.
 */
fun Modifier.rowClickable(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    longClickLabel: String,
    checked: Boolean?,
): Modifier = combinedClickable(
    role = if (checked != null) Role.Checkbox else null,
    onLongClickLabel = longClickLabel.takeIf { onLongClick != null && checked == null },
    onLongClick = onLongClick,
    onClick = onClick,
).semantics { if (checked != null) toggleableState = ToggleableState(checked) }

/** Casilla de una fila: solo se ve, la que se toca es la fila entera. */
@Composable
fun RowCheckbox(checked: Boolean) {
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        Checkbox(checked = checked, onCheckedChange = null)
    }
}
