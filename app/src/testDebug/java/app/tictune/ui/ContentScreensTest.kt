package app.tictune.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import app.tictune.core.fake.FakePlaylistRepository
import app.tictune.core.model.AnnouncerSettings
import app.tictune.core.model.AppPalette
import app.tictune.core.model.RepeatMode
import app.tictune.core.model.SearchResults
import app.tictune.core.model.ThemeMode
import app.tictune.ui.albums.AlbumDetailScreen
import app.tictune.ui.albums.AlbumDetailUiState
import app.tictune.ui.albums.AlbumsScreen
import app.tictune.ui.announcer.AnnouncerActions
import app.tictune.ui.announcer.AnnouncerSettingsScreen
import app.tictune.ui.announcer.AnnouncerSettingsUiState
import app.tictune.ui.announcer.IntervalOptions
import app.tictune.ui.artists.ArtistDetailScreen
import app.tictune.ui.artists.ArtistDetailUiState
import app.tictune.ui.artists.ArtistsScreen
import app.tictune.ui.common.AnnouncerIndicator
import app.tictune.ui.common.ListUiState
import app.tictune.ui.common.LocalMessages
import app.tictune.ui.common.Messages
import app.tictune.ui.common.UpdatedDay
import app.tictune.ui.player.PlayerActions
import app.tictune.ui.player.PlayerScreen
import app.tictune.ui.player.PlayerUiState
import app.tictune.ui.playlists.PlaylistDetailActions
import app.tictune.ui.playlists.PlaylistDetailScreen
import app.tictune.ui.playlists.PlaylistDetailUiState
import app.tictune.ui.preview.PreviewData
import app.tictune.ui.preview.TicTunePreview
import app.tictune.ui.queue.QueueItem
import app.tictune.ui.queue.QueueScreen
import app.tictune.ui.queue.QueueUiState
import app.tictune.ui.search.SearchScreen
import app.tictune.ui.search.SearchSection
import app.tictune.ui.search.SearchUiState
import app.tictune.ui.settings.SettingsActions
import app.tictune.ui.settings.SettingsScreen
import app.tictune.ui.settings.SettingsUiState
import app.tictune.ui.songmenu.SongDestinations
import app.tictune.ui.songmenu.SongMenuHost
import app.tictune.ui.songmenu.SongMenuViewModel
import app.tictune.ui.testing.TestLibraryRepository
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Cada pantalla con datos, y los gestos que no se pueden probar sin emulador. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "h800dp")
class ContentScreensTest {

    @get:Rule
    val compose = createComposeRule()

    private val songs = PreviewData.songs.take(5)
    private val snackbars = SnackbarHostState()

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        val messages = Messages(snackbars, rememberCoroutineScope())
        CompositionLocalProvider(LocalMessages provides messages) {
            TicTunePreview(content)
        }
    }

    /** Arrastra el asa de una canción [rows] filas hacia abajo, en pasos como los de un dedo. */
    private fun dragDown(title: String, rows: Int) {
        val handle = compose.onNodeWithContentDescription("Arrastrar para reordenar $title")
        handle.performTouchInput { down(center) }
        val rowPx = with(compose.density) { 64 * density }
        repeat(rows * 8) {
            handle.performTouchInput { moveBy(Offset(0f, rowPx / 8)) }
            compose.waitForIdle()
        }
        handle.performTouchInput { up() }
        compose.waitForIdle()
    }

    private fun editingPlaylist() = PlaylistDetailUiState.Content(
        playlist = PreviewData.playlists.first(),
        songs = songs,
        currentSongId = null,
        isEditing = true,
        updated = UpdatedDay.Today,
    )

    @Test
    fun `arrastrar en la playlist mueve una sola vez al soltar`() {
        val moves = mutableListOf<Pair<Long, Int>>()
        show {
            PlaylistDetailScreen(
                state = editingPlaylist(),
                onBack = {},
                actions = PlaylistDetailActions(onMove = { id, to -> moves += id to to }),
            )
        }

        dragDown(songs[0].title, rows = 2)

        assertEquals(listOf(songs[0].id to 2), moves)
    }

    @Test
    fun `deslizar en la playlist quita la cancion`() {
        val removed = mutableListOf<Long>()
        show {
            PlaylistDetailScreen(
                state = editingPlaylist(),
                onBack = {},
                actions = PlaylistDetailActions(onRemove = { removed += it }),
            )
        }

        compose.onNodeWithText(songs[1].title).performTouchInput { swipeLeft() }
        compose.waitForIdle()

        assertEquals(listOf(songs[1].id), removed)
    }

    @Test
    fun `una cancion devuelta con Deshacer no se vuelve a quitar sola`() {
        var visible by mutableStateOf(songs)
        val removed = mutableListOf<Long>()
        show {
            PlaylistDetailScreen(
                state = editingPlaylist().copy(songs = visible),
                onBack = {},
                actions = PlaylistDetailActions(
                    onRemove = { id ->
                        removed += id
                        visible = visible.filterNot { it.id == id }
                    },
                ),
            )
        }

        compose.onNodeWithText(songs[1].title).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        visible = songs
        compose.waitForIdle()

        assertEquals(listOf(songs[1].id), removed)
        compose.onNodeWithText(songs[1].title).assertIsDisplayed()
    }

    @Test
    fun `el campo de buscar muestra lo escrito sin esperar al ViewModel`() {
        val typed = mutableListOf<String>()
        show {
            SearchScreen(
                initialQuery = "",
                state = SearchUiState.Initial,
                onBack = {}, onQueryChange = { typed += it }, onShowAll = {}, onSongClick = {},
                onSongMenu = {}, onAlbum = {}, onArtist = {},
            )
        }

        compose.onNode(hasSetTextAction()).performTextInput("mar")
        compose.onNode(hasSetTextAction()).performTextInput("ea")

        compose.onNode(hasSetTextAction()).assertTextContains("marea")
        assertEquals(listOf("mar", "marea"), typed)
        compose.onNodeWithContentDescription("Borrar búsqueda").performClick()
        compose.onNodeWithText("Buscar en tu música").assertExists()
        assertEquals("", typed.last())
    }

    private fun queueWithCurrent(order: List<Int>, current: Int) = QueueUiState.Content(
        order.map { QueueItem("e$it", songs[it], isCurrent = it == current) },
    )

    @Test
    fun `un arrastre en la cola no se pierde si cambia la cancion`() {
        var current by mutableStateOf(0)
        val moves = mutableListOf<Pair<String, Int>>()
        show {
            QueueScreen(
                state = queueWithCurrent(listOf(0, 1, 2, 3, 4), current),
                onBack = {}, onEntryClick = {}, onSongMenu = {},
                onMove = { id, to -> moves += id to to },
                onRemove = {},
            )
        }
        val handle = compose.onNodeWithContentDescription("Arrastrar para reordenar ${songs[1].title}")
        val step = with(compose.density) { 8.dp.toPx() }

        handle.performTouchInput { down(center) }
        repeat(8) {
            handle.performTouchInput { moveBy(Offset(0f, step)) }
            compose.waitForIdle()
        }
        current = 3 // termina la canción a mitad del arrastre
        compose.waitForIdle()
        repeat(8) {
            handle.performTouchInput { moveBy(Offset(0f, step)) }
            compose.waitForIdle()
        }
        handle.performTouchInput { up() }
        compose.waitForIdle()

        assertEquals(listOf("e1" to 3), moves)
    }

    @Test
    fun `si la cola vuelve al orden anterior no reaparece el arrastrado`() {
        var order by mutableStateOf(listOf(0, 1, 2))
        show {
            QueueScreen(
                state = queueWithCurrent(order, 0),
                onBack = {}, onEntryClick = {}, onSongMenu = {},
                onMove = { _, to -> order = listOf(0, 2, 1).also { check(to == 2) } },
                onRemove = {},
            )
        }
        fun top(index: Int) =
            compose.onNodeWithText(songs[index].title).fetchSemanticsNode().positionInRoot.y

        dragDown(songs[1].title, rows = 1)
        assertTrue(top(2) < top(1))

        order = listOf(0, 1, 2)
        compose.waitForIdle()

        assertTrue(top(1) < top(2))
    }

    private val queue = songs.mapIndexed { index, song -> QueueItem("e$index", song, isCurrent = index == 0) }

    @Test
    fun `la cola marca la actual, salta, reordena y quita`() {
        val clicks = mutableListOf<String>()
        val moves = mutableListOf<Pair<String, Int>>()
        val removed = mutableListOf<String>()
        show {
            QueueScreen(
                state = QueueUiState.Content(queue),
                onBack = {},
                onEntryClick = { clicks += it },
                onSongMenu = {},
                onMove = { id, to -> moves += id to to },
                onRemove = { removed += it },
            )
        }

        compose.onNodeWithText("Sonando").assertExists()
        compose.onNodeWithText(songs[2].title).performClick()
        dragDown(songs[1].title, rows = 2)
        compose.onNodeWithText(songs[4].title).performTouchInput { swipeLeft() }
        compose.waitForIdle()

        assertEquals(listOf("e2"), clicks)
        assertEquals(listOf("e1" to 3), moves)
        assertEquals(listOf("e4"), removed)
    }

    private fun playerState() = PlayerUiState.Content(
        song = songs[0],
        isPlaying = true,
        positionMs = 10_000,
        durationMs = 200_000,
        shuffleEnabled = false,
        repeatMode = RepeatMode.OFF,
        indicator = AnnouncerIndicator.Off,
    )

    @Test
    fun `la barra del reproductor salta una vez y los controles responden`() {
        val seeks = mutableListOf<Long>()
        var toggles = 0
        var repeats = 0
        show {
            PlayerScreen(
                state = playerState(),
                actions = PlayerActions(
                    onSeek = { seeks += it },
                    onTogglePlayPause = { toggles++ },
                    onCycleRepeat = { repeats++ },
                ),
            )
        }

        compose.onNodeWithContentDescription("Posición de la canción")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.5f) }
        compose.onNodeWithContentDescription("Pausar").performClick()
        compose.onNodeWithContentDescription("Repetir apagado").performClick()
        compose.onNodeWithContentDescription("Aleatorio desactivado").assertExists()
        compose.onNodeWithText("Cola").assertExists()

        assertEquals(listOf(100_000L), seeks)
        assertEquals(1, toggles)
        assertEquals(1, repeats)
    }

    @Test
    fun `deslizar hacia abajo cierra el reproductor`() {
        var closed = 0
        show { PlayerScreen(playerState(), PlayerActions(onClose = { closed++ })) }

        compose.onNodeWithText(songs[0].title).performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 600f)
        }
        compose.waitForIdle()

        assertEquals(1, closed)
    }

    @Test
    fun `buscar enseña cinco por seccion y ofrece ver todo`() {
        val shown = mutableListOf<SearchSection>()
        show {
            SearchScreen(
                initialQuery = "mar",
                state = SearchUiState.Results(
                    SearchResults(PreviewData.songs.take(7), emptyList(), emptyList()),
                    expanded = emptySet(),
                    currentSongId = null,
                ),
                onBack = {}, onQueryChange = {}, onShowAll = { shown += it }, onSongClick = {},
                onSongMenu = {}, onAlbum = {}, onArtist = {},
            )
        }

        compose.onAllNodesWithContentDescription("Opciones de", substring = true).assertCountEquals(5)
        compose.onNodeWithText("Ver todo").performClick()

        assertEquals(listOf(SearchSection.SONGS), shown)
    }

    @Test
    fun `las listas y detalles de la biblioteca se dibujan y navegan`() {
        var screen by mutableStateOf(0)
        val opened = mutableListOf<Long>()
        val album = PreviewData.albums.first()
        val artist = PreviewData.artists.first()
        show {
            when (screen) {
                0 -> AlbumsScreen(ListUiState.Content(PreviewData.albums), {}, {}, { opened += it }, {})
                1 -> ArtistsScreen(ListUiState.Content(PreviewData.artists), {}, {}, { opened += it }, {})
                2 -> AlbumDetailScreen(
                    AlbumDetailUiState.Content(album, songs, songs[0].id),
                    {}, {}, {}, { opened += it }, {},
                )
                else -> ArtistDetailScreen(
                    ArtistDetailUiState.Content(artist, PreviewData.albums.take(2), songs, null),
                    {}, { opened += it }, {}, {}, {},
                )
            }
        }

        compose.onNodeWithText(album.title).performClick()
        screen = 1
        compose.onNodeWithText(artist.name).performClick()
        screen = 2
        compose.onNodeWithText("Reproducir").assertIsEnabled()
        compose.onNodeWithText(songs[1].title).performClick()
        screen = 3
        compose.onNodeWithText(PreviewData.albums[1].title).performClick()

        assertEquals(listOf(album.id, artist.id, songs[1].id, PreviewData.albums[1].id), opened)
    }

    @Test
    fun `una playlist vacia deshabilita reproducir y aleatorio`() {
        show {
            PlaylistDetailScreen(
                state = editingPlaylist().copy(songs = emptyList(), isEditing = false),
                onBack = {},
                actions = PlaylistDetailActions(),
            )
        }

        compose.onNodeWithText("Esta playlist está vacía").assertExists()
        compose.onNodeWithText("Reproducir").assertIsNotEnabled()
        compose.onNodeWithText("Aleatorio").assertIsNotEnabled()
    }

    @Test
    fun `ajustes ofrece las tres paletas y los tres temas`() {
        val palettes = mutableListOf<AppPalette>()
        val themes = mutableListOf<ThemeMode>()
        show {
            SettingsScreen(
                state = SettingsUiState.Content(
                    ThemeMode.SYSTEM, AppPalette.COBRE, AnnouncerSettings(), 2, isScanning = false,
                ),
                actions = SettingsActions(
                    onPaletteSelected = { palettes += it },
                    onThemeSelected = { themes += it },
                ),
            )
        }

        compose.onNodeWithText("Índigo").performClick()
        compose.onNodeWithText("Claro").performClick()
        compose.onNodeWithText("Cada 30 minutos, alineado al reloj").assertExists()
        compose.onNodeWithText("Hecho con Media3 y Jetpack Compose").performScrollTo().assertExists()

        assertEquals(listOf(AppPalette.INDIGO), palettes)
        assertEquals(listOf(ThemeMode.LIGHT), themes)
    }

    @Test
    fun `sin voz en espanol se ofrece instalarla y no se puede probar`() {
        var installs = 0
        show {
            AnnouncerSettingsScreen(
                state = AnnouncerSettingsUiState.Content(
                    AnnouncerSettings(enabled = true), emptyList(),
                    AnnouncerIndicator.MissingVoice,
                ),
                actions = AnnouncerActions(onInstallVoice = { installs++ }),
            )
        }

        compose.onNodeWithText("Instalar voz").performClick()
        compose.onNodeWithText("Probar").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Decir la hora: falta la voz").performScrollTo().assertExists()

        assertEquals(1, installs)
    }

    @Test
    fun `con el anuncio apagado probar sigue funcionando`() {
        var tests = 0
        show {
            AnnouncerSettingsScreen(
                state = AnnouncerSettingsUiState.Content(
                    AnnouncerSettings(enabled = false), emptyList(),
                    AnnouncerIndicator.Off,
                ),
                actions = AnnouncerActions(onTest = { tests++ }),
            )
        }

        compose.onNodeWithText("Cambiar").assertIsNotEnabled()
        compose.onNodeWithText("Probar").performScrollTo().performClick()

        assertEquals(1, tests)
    }

    @Test
    fun `el selector personalizado solo funciona al elegir Personalizado`() {
        var minutes by mutableStateOf(30)
        show { IntervalOptions(minutes, onChange = { minutes = it }, allowOneMinute = false) }

        compose.onNodeWithContentDescription("Más minutos").assertIsNotEnabled()
        compose.onNodeWithText("Personalizado").performClick()
        compose.onNodeWithContentDescription("Más minutos").performScrollTo().performClick()
        compose.waitForIdle()

        assertEquals(35, minutes)
        compose.onNodeWithText("1 minuto").assertDoesNotExist()
    }

    @Test
    fun `el menu por cancion agrega a una playlist existente`() {
        val playlists = FakePlaylistRepository(TestLibraryRepository())
        lateinit var viewModel: SongMenuViewModel
        val albums = mutableListOf<Long>()
        show {
            viewModel = remember { SongMenuViewModel(playlists) }
            SongMenuHost(viewModel, SongDestinations(onAlbum = { albums += it }, onArtist = {}))
        }

        compose.runOnIdle { viewModel.open(songs[0]) }
        compose.onNodeWithText("Ir al álbum").performClick()
        compose.runOnIdle { viewModel.open(songs[0]) }
        compose.onNodeWithText("Agregar a playlist").performClick()
        compose.onNodeWithText("Para el coche").performClick()
        compose.waitUntil(5_000) { snackbars.currentSnackbarData != null }

        assertEquals(listOf(songs[0].albumId), albums)
        assertEquals("Agregada a «Para el coche»", snackbars.currentSnackbarData?.visuals?.message)
    }
}
