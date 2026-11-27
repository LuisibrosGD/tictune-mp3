package app.tictune.ui.albums

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.R
import app.tictune.core.model.Album
import app.tictune.core.model.Song
import app.tictune.ui.common.LocalMessages
import app.tictune.ui.common.formatDuration
import app.tictune.ui.components.Artwork
import app.tictune.ui.components.ArtworkStyle
import app.tictune.ui.components.BackTopBar
import app.tictune.ui.components.LoadingState
import app.tictune.ui.components.PlayButtons
import app.tictune.ui.components.SongMenuButton
import app.tictune.ui.preview.PreviewData
import app.tictune.ui.preview.TicTunePreview
import app.tictune.ui.songmenu.SongDestinations
import app.tictune.ui.songmenu.SongMenuHost
import app.tictune.ui.songmenu.SongMenuViewModel

@Composable
fun AlbumDetailRoute(
    onBack: () -> Unit,
    destinations: SongDestinations,
    viewModel: AlbumDetailViewModel = hiltViewModel(),
    songMenu: SongMenuViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messages = LocalMessages.current
    val goneMessage = stringResource(R.string.album_gone)
    if (state == AlbumDetailUiState.Gone) {
        LaunchedEffect(Unit) {
            messages.show(goneMessage)
            onBack()
        }
    }
    AlbumDetailScreen(
        state = state,
        onBack = onBack,
        onPlay = viewModel::onPlay,
        onShuffle = viewModel::onShuffle,
        onSongClick = viewModel::onSongClick,
        onSongMenu = songMenu::open,
    )
    SongMenuHost(songMenu, destinations)
}

@Composable
fun AlbumDetailScreen(
    state: AlbumDetailUiState,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onSongClick: (Long) -> Unit,
    onSongMenu: (Song) -> Unit,
) {
    Scaffold(
        topBar = {
            BackTopBar((state as? AlbumDetailUiState.Content)?.album?.title.orEmpty(), onBack)
        },
    ) { padding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(padding)
        if (state !is AlbumDetailUiState.Content) {
            LoadingState(modifier)
            return@Scaffold
        }
        LazyColumn(modifier = modifier, contentPadding = PaddingValues(bottom = 16.dp)) {
            item(key = "header") { AlbumHeader(state.album, state.songs.size) }
            item(key = "actions") {
                PlayButtons(
                    onPlay = onPlay,
                    onShuffle = onShuffle,
                    enabled = state.songs.isNotEmpty(),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            itemsIndexed(state.songs, key = { _, song -> song.id }) { index, song ->
                TrackRow(
                    number = song.trackNumber ?: (index + 1),
                    song = song,
                    highlighted = song.id == state.currentSongId,
                    onClick = { onSongClick(song.id) },
                    onMenu = { onSongMenu(song) },
                )
            }
        }
    }
}

@Composable
private fun AlbumHeader(album: Album, songCount: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(album.artworkUri, Modifier.size(112.dp), ArtworkStyle.LARGE, cornerRadius = 12.dp)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(album.artist, style = MaterialTheme.typography.titleSmall)
            val songs = pluralStringResource(R.plurals.song_count, songCount, songCount)
            Text(
                text = album.year?.let { stringResource(R.string.counts_joined, it.toString(), songs) } ?: songs,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Pista numerada, sin carátula: ya está en la cabecera. */
@Composable
private fun TrackRow(
    number: Int,
    song: Song,
    highlighted: Boolean,
    onClick: () -> Unit,
    onMenu: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val titleColor = if (highlighted) colors.onSecondaryContainer else colors.onSurface
    val detailColor = if (highlighted) colors.onSecondaryContainer else colors.onSurfaceVariant
    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .background(if (highlighted) colors.secondaryContainer else colors.surface)
            .clickable(onClick = onClick)
            .semantics { if (highlighted) selected = true }
            .heightIn(min = 56.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = number.toString(),
            style = MaterialTheme.typography.bodySmall,
            color = detailColor,
            modifier = Modifier.widthIn(min = 16.dp),
        )
        Text(
            text = song.title,
            style = MaterialTheme.typography.bodyLarge,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = formatDuration(song.durationMs),
            style = MaterialTheme.typography.bodySmall,
            color = detailColor,
        )
        SongMenuButton(song.title, onMenu)
    }
}

@PreviewLightDark
@Composable
private fun AlbumDetailPreview() = TicTunePreview {
    val album = PreviewData.albums.first()
    val songs = PreviewData.songs.filter { it.albumId == album.id }
    AlbumDetailScreen(
        state = AlbumDetailUiState.Content(album, songs, songs.first().id),
        onBack = {}, onPlay = {}, onShuffle = {}, onSongClick = {}, onSongMenu = {},
    )
}
