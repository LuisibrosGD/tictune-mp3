package app.tictune.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tictune.R
import app.tictune.core.model.Artist
import app.tictune.core.model.Playlist
import app.tictune.core.model.Song
import app.tictune.ui.common.formatDuration

/**
 * Fila base de la app (64 dp): algo a la izquierda, dos líneas y lo que haga falta a la derecha.
 * Con [highlighted] marca la canción que está sonando; con [checked] distinto de `null` está en el
 * modo selección y es una casilla.
 */
@Composable
fun MediaRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    checked: Boolean? = null,
    onLongClick: (() -> Unit)? = null,
    startPadding: Dp = 16.dp,
    leading: @Composable () -> Unit,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val marked = highlighted || checked == true
    val titleColor = if (marked) colors.onSecondaryContainer else colors.onSurface
    val detailColor = if (marked) colors.onSecondaryContainer else colors.onSurfaceVariant
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(if (marked) colors.secondaryContainer else colors.surface)
            .rowClickable(onClick, onLongClick, stringResource(R.string.selection_start), checked)
            .semantics { if (highlighted) selected = true }
            .heightIn(min = 64.dp)
            .padding(start = startPadding, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading()
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = detailColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        CompositionLocalProvider(LocalContentColor provides detailColor) {
            trailing()
        }
    }
}

/**
 * Fila de canción con carátula, y duración y menú ⋮ opcionales. En el modo selección la casilla
 * sustituye al menú y no se resalta la que suena.
 */
@Composable
fun SongRow(
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    subtitle: String = stringResource(R.string.song_subtitle, song.artist, song.album),
    showDuration: Boolean = true,
    checked: Boolean? = null,
    onLongClick: (() -> Unit)? = null,
    onMenu: (() -> Unit)? = null,
) {
    MediaRow(
        title = song.title,
        subtitle = subtitle,
        onClick = onClick,
        modifier = modifier,
        highlighted = highlighted && checked == null,
        checked = checked,
        onLongClick = onLongClick,
        leading = { Artwork(song.artworkUri, Modifier.size(48.dp)) },
    ) {
        if (showDuration) {
            Text(formatDuration(song.durationMs), style = MaterialTheme.typography.bodySmall)
        }
        if (checked != null) {
            RowCheckbox(checked)
        } else if (onMenu != null) {
            SongMenuButton(song.title, onMenu)
        }
    }
}

@Composable
fun SongMenuButton(songTitle: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            imageVector = Icons.Rounded.MoreVert,
            contentDescription = stringResource(R.string.song_options, songTitle),
        )
    }
}

@Composable
fun ArtistRow(artist: Artist, onClick: () -> Unit, modifier: Modifier = Modifier) {
    MediaRow(
        title = artist.name,
        subtitle = stringResource(
            R.string.counts_joined,
            pluralStringResource(R.plurals.album_count, artist.albumCount, artist.albumCount),
            pluralStringResource(R.plurals.song_count, artist.songCount, artist.songCount),
        ),
        onClick = onClick,
        modifier = modifier,
        leading = { ArtistAvatar(Modifier.size(40.dp)) },
    )
}

@Composable
fun PlaylistRow(playlist: Playlist, onClick: () -> Unit, modifier: Modifier = Modifier) {
    MediaRow(
        title = playlist.name,
        subtitle = pluralStringResource(R.plurals.song_count, playlist.songCount, playlist.songCount),
        onClick = onClick,
        modifier = modifier,
        leading = { PlaylistArtwork(Modifier.size(40.dp)) },
    )
}

@Composable
fun NewPlaylistRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = stringResource(R.string.playlists_new),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}
