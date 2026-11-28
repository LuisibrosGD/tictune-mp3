package app.tictune.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.R
import app.tictune.core.model.Album
import app.tictune.core.model.Artist
import app.tictune.core.model.SearchResults
import app.tictune.core.model.Song
import app.tictune.ui.components.AlbumCard
import app.tictune.ui.components.ArtistRow
import app.tictune.ui.components.BackButton
import app.tictune.ui.components.EmptyState
import app.tictune.ui.components.SelectionTopBar
import app.tictune.ui.components.SongRow
import app.tictune.ui.components.SongSelection
import app.tictune.ui.preview.PreviewData
import app.tictune.ui.preview.TicTunePreview
import app.tictune.ui.songmenu.SongDestinations
import app.tictune.ui.songmenu.SongMenuHost
import app.tictune.ui.songmenu.SongMenuViewModel
import app.tictune.ui.songmenu.songSelection

private const val SECTION_LIMIT = 5
private const val SEARCH_BAR_STATE = "searchBar"

@Composable
fun SearchRoute(
    onBack: () -> Unit,
    destinations: SongDestinations,
    viewModel: SearchViewModel = hiltViewModel(),
    songMenu: SongMenuViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Todas las encontradas, también las que oculta «Ver todo»; `null` mientras no hay búsqueda.
    val songs = when (val current = state) {
        SearchUiState.Initial -> null
        is SearchUiState.NoResults -> emptyList()
        is SearchUiState.Results -> current.results.songs
    }
    SearchScreen(
        initialQuery = viewModel.initialQuery,
        state = state,
        onBack = onBack,
        onQueryChange = viewModel::onQueryChange,
        onShowAll = viewModel::onShowAll,
        onSongClick = viewModel::onSongClick,
        onSongMenu = songMenu::open,
        onAlbum = destinations.onAlbum,
        onArtist = destinations.onArtist,
        selection = songSelection(songMenu, songs),
    )
    SongMenuHost(songMenu, destinations)
}

@Composable
fun SearchScreen(
    initialQuery: String,
    state: SearchUiState,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onShowAll: (SearchSection) -> Unit,
    onSongClick: (Long) -> Unit,
    onSongMenu: (Song) -> Unit,
    onAlbum: (Long) -> Unit,
    onArtist: (Long) -> Unit,
    selection: SongSelection = SongSelection(),
) {
    // Mientras manda la barra de selección, el campo guarda lo escrito y no reabre el teclado.
    val searchBarState = rememberSaveableStateHolder()
    Scaffold(
        topBar = {
            if (selection.isActive) {
                val songs = (state as? SearchUiState.Results)?.results?.songs.orEmpty()
                SelectionTopBar(songs, selection)
            } else {
                searchBarState.SaveableStateProvider(SEARCH_BAR_STATE) {
                    SearchBar(initialQuery, onQueryChange, onBack)
                }
            }
        },
    ) { padding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .imePadding()
        when (state) {
            SearchUiState.Initial -> EmptyState(
                icon = Icons.Rounded.Search,
                title = stringResource(R.string.search_initial),
                modifier = modifier,
            )
            is SearchUiState.NoResults -> EmptyState(
                icon = Icons.Rounded.Search,
                title = stringResource(R.string.search_no_results_title, state.query),
                body = stringResource(R.string.search_no_results_body),
                modifier = modifier,
            )
            is SearchUiState.Results -> LazyColumn(
                modifier = modifier,
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                songSection(state, selection, onShowAll, onSongClick, onSongMenu)
                albumSection(state, onShowAll, onAlbum)
                artistSection(state, onShowAll, onArtist)
            }
        }
    }
}

private fun <T> SearchUiState.Results.visible(section: SearchSection, items: List<T>): List<T> =
    if (section in expanded) items else items.take(SECTION_LIMIT)

private fun LazyListScope.sectionHeader(
    state: SearchUiState.Results,
    section: SearchSection,
    title: Int,
    size: Int,
    onShowAll: (SearchSection) -> Unit,
) {
    item(key = "title-$section") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (size > SECTION_LIMIT && section !in state.expanded) {
                TextButton(onClick = { onShowAll(section) }) {
                    Text(stringResource(R.string.search_show_all))
                }
            }
        }
    }
}

private fun LazyListScope.songSection(
    state: SearchUiState.Results,
    selection: SongSelection,
    onShowAll: (SearchSection) -> Unit,
    onSongClick: (Long) -> Unit,
    onSongMenu: (Song) -> Unit,
) {
    val songs = state.results.songs
    if (songs.isEmpty()) return
    sectionHeader(state, SearchSection.SONGS, R.string.section_songs, songs.size, onShowAll)
    items(state.visible(SearchSection.SONGS, songs), key = { "song-${it.id}" }) { song ->
        SongRow(
            song = song,
            showDuration = false,
            highlighted = song.id == state.currentSongId,
            checked = selection.checked(song.id),
            onClick = { selection.click(song.id, onSongClick) },
            onLongClick = { selection.onToggle(song.id) },
            onMenu = { onSongMenu(song) },
        )
    }
}

private fun LazyListScope.albumSection(
    state: SearchUiState.Results,
    onShowAll: (SearchSection) -> Unit,
    onAlbum: (Long) -> Unit,
) {
    val albums = state.results.albums
    if (albums.isEmpty()) return
    sectionHeader(state, SearchSection.ALBUMS, R.string.section_albums, albums.size, onShowAll)
    item(key = "albums") {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(state.visible(SearchSection.ALBUMS, albums), key = Album::id) { album ->
                AlbumCard(
                    album = album,
                    onClick = { onAlbum(album.id) },
                    showArtist = false,
                    titleStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.width(96.dp),
                )
            }
        }
    }
}

private fun LazyListScope.artistSection(
    state: SearchUiState.Results,
    onShowAll: (SearchSection) -> Unit,
    onArtist: (Long) -> Unit,
) {
    val artists = state.results.artists
    if (artists.isEmpty()) return
    sectionHeader(state, SearchSection.ARTISTS, R.string.section_artists, artists.size, onShowAll)
    items(state.visible(SearchSection.ARTISTS, artists), key = { artist: Artist -> "artist-${artist.id}" }) {
        ArtistRow(it, onClick = { onArtist(it.id) })
    }
}

@Composable
private fun SearchBar(initialQuery: String, onQueryChange: (String) -> Unit, onBack: () -> Unit) {
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initialQuery, TextRange(initialQuery.length)))
    }
    fun change(value: TextFieldValue) {
        val textChanged = value.text != field.text
        field = value
        if (textChanged) onQueryChange(value.text)
    }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    // El teclado se abre al entrar, no cada vez que se vuelve de un detalle.
    var focused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!focused) {
            focus.requestFocus()
            focused = true
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackButton(onBack)
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .weight(1f)
                .height(48.dp),
        ) {
            Row(
                modifier = Modifier.padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null)
                BasicTextField(
                    value = field,
                    onValueChange = ::change,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focus),
                    decorationBox = { textField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (field.text.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_hint),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            textField()
                        }
                    },
                )
                if (field.text.isNotEmpty()) {
                    IconButton(onClick = { change(TextFieldValue()) }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.search_clear),
                        )
                    }
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun SearchPreview() = TicTunePreview {
    SearchScreen(
        initialQuery = "mar",
        state = SearchUiState.Results(
            SearchResults(PreviewData.songs.take(7), PreviewData.albums, PreviewData.artists.take(1)),
            expanded = emptySet(),
            currentSongId = null,
        ),
        onBack = {}, onQueryChange = {}, onShowAll = {}, onSongClick = {}, onSongMenu = {},
        onAlbum = {}, onArtist = {},
    )
}
