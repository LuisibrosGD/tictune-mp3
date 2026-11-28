package app.tictune.ui.artists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.R
import app.tictune.core.model.Album
import app.tictune.core.model.Artist
import app.tictune.core.model.Song
import app.tictune.ui.common.LocalMessages
import app.tictune.ui.components.AlbumCard
import app.tictune.ui.components.ArtistAvatar
import app.tictune.ui.components.BackTopBar
import app.tictune.ui.components.LoadingState
import app.tictune.ui.components.SelectionTopBar
import app.tictune.ui.components.SongRow
import app.tictune.ui.components.SongSelection
import app.tictune.ui.preview.PreviewData
import app.tictune.ui.preview.TicTunePreview
import app.tictune.ui.songmenu.SongDestinations
import app.tictune.ui.songmenu.SongMenuHost
import app.tictune.ui.songmenu.SongMenuViewModel
import app.tictune.ui.songmenu.songSelection

@Composable
fun ArtistDetailRoute(
    onBack: () -> Unit,
    destinations: SongDestinations,
    viewModel: ArtistDetailViewModel = hiltViewModel(),
    songMenu: SongMenuViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messages = LocalMessages.current
    val goneMessage = stringResource(R.string.artist_gone)
    if (state == ArtistDetailUiState.Gone) {
        LaunchedEffect(Unit) {
            messages.show(goneMessage)
            onBack()
        }
    }
    ArtistDetailScreen(
        state = state,
        onBack = onBack,
        onAlbum = destinations.onAlbum,
        onShuffle = viewModel::onShuffle,
        onSongClick = viewModel::onSongClick,
        onSongMenu = songMenu::open,
        selection = songSelection(songMenu, (state as? ArtistDetailUiState.Content)?.songs),
    )
    SongMenuHost(songMenu, destinations)
}

@Composable
fun ArtistDetailScreen(
    state: ArtistDetailUiState,
    onBack: () -> Unit,
    onAlbum: (Long) -> Unit,
    onShuffle: () -> Unit,
    onSongClick: (Long) -> Unit,
    onSongMenu: (Song) -> Unit,
    selection: SongSelection = SongSelection(),
) {
    Scaffold(
        topBar = {
            val content = state as? ArtistDetailUiState.Content
            if (selection.isActive) {
                SelectionTopBar(content?.songs.orEmpty(), selection)
            } else {
                BackTopBar(content?.artist?.name.orEmpty(), onBack)
            }
        },
    ) { padding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(padding)
        if (state !is ArtistDetailUiState.Content) {
            LoadingState(modifier)
            return@Scaffold
        }
        LazyColumn(modifier = modifier, contentPadding = PaddingValues(bottom = 16.dp)) {
            item(key = "header") { ArtistHeader(state.artist, onShuffle, state.songs.isNotEmpty()) }
            item(key = "albumsTitle") { SectionTitle(stringResource(R.string.section_albums)) }
            item(key = "albums") { AlbumStrip(state.albums, onAlbum) }
            item(key = "songsTitle") { SectionTitle(stringResource(R.string.section_songs)) }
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

@Composable
private fun ArtistHeader(artist: Artist, onShuffle: () -> Unit, canShuffle: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtistAvatar(Modifier.size(72.dp))
        Text(
            text = stringResource(
                R.string.counts_joined,
                pluralStringResource(R.plurals.album_count, artist.albumCount, artist.albumCount),
                pluralStringResource(R.plurals.song_count, artist.songCount, artist.songCount),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onShuffle, enabled = canShuffle) {
            Icon(Icons.Rounded.Shuffle, contentDescription = stringResource(R.string.action_shuffle))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun AlbumStrip(albums: List<Album>, onAlbum: (Long) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(albums, key = Album::id) { album ->
            AlbumCard(
                album = album,
                onClick = { onAlbum(album.id) },
                showArtist = false,
                titleStyle = MaterialTheme.typography.bodySmall,
                modifier = Modifier.width(104.dp),
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun ArtistDetailPreview() = TicTunePreview {
    val artist = PreviewData.artists.first()
    val songs = PreviewData.songs.filter { it.artistId == artist.id }
    val albums = PreviewData.albums.filter { album -> songs.any { it.albumId == album.id } }
    ArtistDetailScreen(
        state = ArtistDetailUiState.Content(artist, albums, songs, null),
        onBack = {}, onAlbum = {}, onShuffle = {}, onSongClick = {}, onSongMenu = {},
    )
}
