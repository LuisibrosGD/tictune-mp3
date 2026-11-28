package app.tictune.ui

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import app.tictune.core.fake.FakePlayerController
import app.tictune.core.fake.FakePlaylistRepository
import app.tictune.core.fake.FakeSettingsRepository
import app.tictune.core.model.Song
import app.tictune.core.model.SongSort
import app.tictune.ui.albums.AlbumDetailRoute
import app.tictune.ui.albums.AlbumDetailViewModel
import app.tictune.ui.artists.ArtistDetailRoute
import app.tictune.ui.artists.ArtistDetailViewModel
import app.tictune.ui.common.LocalMessages
import app.tictune.ui.common.Messages
import app.tictune.ui.preview.TicTunePreview
import app.tictune.ui.search.SearchRoute
import app.tictune.ui.search.SearchViewModel
import app.tictune.ui.songmenu.SongDestinations
import app.tictune.ui.songmenu.SongMenuViewModel
import app.tictune.ui.songs.SongsRoute
import app.tictune.ui.songs.SongsViewModel
import app.tictune.ui.testing.TestLibraryRepository
import java.time.Duration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Selección múltiple en las cuatro pantallas con canciones, de la fila a la playlist. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "h800dp")
class SongSelectionScreensTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val library = TestLibraryRepository()
    private val playlists = FakePlaylistRepository(library)
    private val player = FakePlayerController()
    private val snackbars = SnackbarHostState()
    private val destinations = SongDestinations(onAlbum = {}, onArtist = {})
    private var backs = 0

    private val songs: List<Song> = runBlocking { library.observeSongs(SongSort.TITLE).first() }

    private fun show(content: @Composable (SongMenuViewModel) -> Unit) = compose.setContent {
        val messages = Messages(snackbars, rememberCoroutineScope())
        CompositionLocalProvider(LocalMessages provides messages) {
            TicTunePreview { content(remember { SongMenuViewModel(playlists, SavedStateHandle()) }) }
        }
    }

    private fun showSongs() = show { songMenu ->
        SongsRoute(
            onSearch = {},
            onSettings = {},
            destinations = destinations,
            viewModel = remember { SongsViewModel(library, FakeSettingsRepository(), player) },
            songMenu = songMenu,
        )
    }

    private fun longPress(title: String) {
        compose.onNodeWithText(title).performTouchInput { longClick() }
        compose.waitForIdle()
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performClick()

    private fun tapIcon(description: String) = compose.onNodeWithContentDescription(description).performClick()

    private fun assertSelecting(label: String) {
        compose.onNodeWithText(label).assertExists()
        compose.onNodeWithContentDescription("Cancelar selección").assertExists()
    }

    private fun assertNotSelecting() {
        compose.onNodeWithContentDescription("Cancelar selección").assertDoesNotExist()
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState))
            .assertCountEquals(0)
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun awaitMessage(): String? {
        compose.waitUntil(5_000) { snackbars.currentSnackbarData != null }
        return snackbars.currentSnackbarData?.visuals?.message
    }

    private fun idsOf(playlistId: Long) =
        runBlocking { playlists.observePlaylistSongs(playlistId).first().map { it.id } }

    private fun song(id: Long) = songs.first { it.id == id }

    @Test
    fun `mantener pulsada una cancion entra en seleccion sin reproducir`() {
        showSongs()

        longPress(songs[0].title)

        assertSelecting("1 seleccionada")
        compose.onNodeWithText(songs[0].title).assertIsOn()
        compose.onNodeWithText(songs[1].title).assertIsOff()
        compose.onAllNodesWithContentDescription("Opciones de", substring = true).assertCountEquals(0)
        compose.onNodeWithContentDescription("Aleatorio todo").assertDoesNotExist()
        compose.onNodeWithContentDescription("Ajustes").assertDoesNotExist()
        assertEquals(emptyList<Any>(), player.queue.value)
    }

    @Test
    fun `tocar marca y desmarca, el contador lo sigue y sin ninguna se sale`() {
        showSongs()
        longPress(songs[0].title)

        tap(songs[1].title)
        assertSelecting("2 seleccionadas")
        compose.onNodeWithText(songs[1].title).assertIsOn()

        tap(songs[1].title)
        assertSelecting("1 seleccionada")

        tap(songs[0].title)
        assertNotSelecting()
        compose.onNodeWithContentDescription("Aleatorio todo").assertExists()
        assertEquals(emptyList<Any>(), player.queue.value)
    }

    @Test
    fun `seleccionar todo cuenta tambien las que no caben en pantalla`() {
        showSongs()
        longPress(songs[0].title)

        tapIcon("Seleccionar todo")

        assertSelecting("${songs.size} seleccionadas")
    }

    @Test
    fun `la X y Atras cancelan la seleccion`() {
        showSongs()
        longPress(songs[0].title)

        tapIcon("Cancelar selección")
        assertNotSelecting()

        longPress(songs[1].title)
        back()
        assertNotSelecting()
    }

    @Test
    fun `agregar la seleccion a una playlist existente avisa cuantas y sale`() {
        showSongs()
        longPress(songs[0].title)
        tap(songs[1].title)

        tapIcon("Agregar a playlist")
        tap("Para el coche")

        assertEquals("Se agregaron 2 a «Para el coche»", awaitMessage())
        assertNotSelecting()
        assertEquals(listOf(1002L, 1004L, 1006L, 1007L, songs[0].id, songs[1].id), idsOf(2))
    }

    @Test
    fun `si algunas ya estaban se dice cuantas entraron y cuantas no`() {
        showSongs()
        longPress(songs[0].title)
        tap(song(1007).title)

        tapIcon("Agregar a playlist")
        tap("Para el coche")

        assertEquals("Se agregó 1 a «Para el coche» (1 ya estaba)", awaitMessage())
        assertNotSelecting()
    }

    @Test
    fun `el aviso parcial usa los plurales`() {
        showSongs()
        longPress(songs[0].title)
        tap(songs[1].title)
        tap(song(1007).title)
        tap(song(1004).title)

        tapIcon("Agregar a playlist")
        tap("Para el coche")

        assertEquals("Se agregaron 2 a «Para el coche» (2 ya estaban)", awaitMessage())
    }

    @Test
    fun `una sola cancion elegida usa el aviso de una`() {
        showSongs()
        longPress(songs[0].title)

        tapIcon("Agregar a playlist")
        tap("Para el coche")

        assertEquals("Agregada a «Para el coche»", awaitMessage())
    }

    @Test
    fun `elegir solo repetidas avisa de que ya estaban`() {
        showSongs()
        longPress(song(1007).title)

        tapIcon("Agregar a playlist")
        tap("Para el coche")

        assertEquals("Ya estaba en «Para el coche»", awaitMessage())
        assertNotSelecting()
        assertEquals(listOf(1002L, 1004L, 1006L, 1007L), idsOf(2))
    }

    @Test
    fun `varias repetidas se avisan en plural`() {
        showSongs()
        longPress(song(1007).title)
        tap(song(1004).title)

        tapIcon("Agregar a playlist")
        tap("Para el coche")

        assertEquals("Ya estaban en «Para el coche»", awaitMessage())
    }

    @Test
    fun `cerrar la hoja sin elegir conserva la seleccion`() {
        showSongs()
        longPress(songs[0].title)
        tapIcon("Agregar a playlist")
        tap("Nueva playlist")
        compose.onNodeWithText("Ponle un nombre a tu playlist").assertExists()

        tap("Cancelar")

        assertSelecting("1 seleccionada")
    }

    @Test
    fun `nueva playlist recibe las elegidas en el orden visible`() {
        showSongs()
        // Se marcan al revés de como se ven.
        longPress(songs[3].title)
        tap(songs[1].title)
        tap(songs[0].title)

        tapIcon("Agregar a playlist")
        tap("Nueva playlist")
        compose.onNodeWithText("Nombre").performTextInput("Viaje")
        tap("Crear")

        assertEquals("Se agregaron 3 a «Viaje»", awaitMessage())
        assertNotSelecting()
        val created = runBlocking { playlists.observePlaylists().first().first { it.name == "Viaje" } }
        assertEquals(listOf(songs[0].id, songs[1].id, songs[3].id), idsOf(created.id))
    }

    @Test
    fun `en el detalle de album se eligen pistas y Atras no sale de la pantalla`() {
        val album = runBlocking { library.observeAlbums().first().first { it.id == 104L } }
        val tracks = runBlocking { library.observeAlbumSongs(album.id).first() }
        show { songMenu ->
            AlbumDetailRoute(
                onBack = { backs++ },
                destinations = destinations,
                viewModel = remember {
                    AlbumDetailViewModel(SavedStateHandle(mapOf("albumId" to album.id)), library, player)
                },
                songMenu = songMenu,
            )
        }
        longPress(tracks[0].title)
        assertSelecting("1 seleccionada")
        compose.onNodeWithText(tracks[0].title).assertIsOn()

        back()
        assertNotSelecting()

        longPress(tracks[1].title)
        tapIcon("Seleccionar todo")
        assertSelecting("${tracks.size} seleccionadas")
        tapIcon("Agregar a playlist")
        tap("Para el coche")

        assertEquals("Se agregaron ${tracks.size} a «Para el coche»", awaitMessage())
        assertEquals(tracks.map { it.id }, idsOf(2).drop(4))
        assertEquals(0, backs)
        assertEquals(emptyList<Any>(), player.queue.value)
    }

    @Test
    fun `en el detalle de artista se agrega la seleccion`() {
        val tracks = runBlocking { library.observeArtistSongs(4).first() }
        show { songMenu ->
            ArtistDetailRoute(
                onBack = { backs++ },
                destinations = destinations,
                viewModel = remember {
                    ArtistDetailViewModel(SavedStateHandle(mapOf("artistId" to 4L)), library, player)
                },
                songMenu = songMenu,
            )
        }

        longPress(tracks[0].title)
        tap(tracks[1].title)
        assertSelecting("2 seleccionadas")
        tapIcon("Agregar a playlist")
        tap("Para el coche")

        assertEquals("Se agregaron 2 a «Para el coche»", awaitMessage())
        assertNotSelecting()
        assertEquals(listOf(tracks[0].id, tracks[1].id), idsOf(2).drop(4))
    }

    @Test
    fun `en buscar seleccionar todo marca tambien las que oculta Ver todo`() {
        val found = runBlocking { library.search("mar").songs }
        show { songMenu ->
            SearchRoute(
                onBack = { backs++ },
                destinations = destinations,
                viewModel = remember {
                    SearchViewModel(SavedStateHandle(mapOf("query" to "mar")), library, player)
                },
                songMenu = songMenu,
            )
        }
        // La búsqueda espera 300 ms sin escribir.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400))
        compose.waitForIdle()

        longPress(found[0].title)
        assertSelecting("1 seleccionada")
        compose.onNodeWithText("Ver todo").assertExists()
        tapIcon("Seleccionar todo")

        assertSelecting("${found.size} seleccionadas")
        compose.onNodeWithText("Ver todo").assertExists()
        tapIcon("Agregar a playlist")
        tap("Nueva playlist")
        compose.onNodeWithText("Nombre").performTextInput("Mar")
        tap("Crear")

        assertEquals("Se agregaron ${found.size} a «Mar»", awaitMessage())
        assertNotSelecting()
        // El campo vuelve con lo que se había escrito.
        compose.onNodeWithText("mar").assertExists()
        val created = runBlocking { playlists.observePlaylists().first().first { it.name == "Mar" } }
        assertEquals(found.map { it.id }, idsOf(created.id))
        assertEquals(0, backs)
    }

    @Test
    fun `la pulsacion larga vibra una vez`() {
        val haptics = mutableListOf<HapticFeedbackType>()
        val recorder = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                haptics += hapticFeedbackType
            }
        }
        show { songMenu ->
            CompositionLocalProvider(LocalHapticFeedback provides recorder) {
                SongsRoute(
                    onSearch = {},
                    onSettings = {},
                    destinations = destinations,
                    viewModel = remember { SongsViewModel(library, FakeSettingsRepository(), player) },
                    songMenu = songMenu,
                )
            }
        }

        longPress(songs[0].title)

        assertEquals(listOf(HapticFeedbackType.LongPress), haptics)
    }

    @Test
    fun `las filas en seleccion son casillas`() {
        showSongs()
        longPress(songs[0].title)

        compose.onNodeWithText(songs[1].title)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
    }

    @Test
    fun `una cancion borrada sale de la seleccion y sin ninguna se sale`() {
        showSongs()
        longPress(songs[0].title)
        tap(songs[1].title)

        compose.runOnIdle { library.remove(songs[1].id) }
        compose.waitForIdle()
        assertSelecting("1 seleccionada")

        compose.runOnIdle { library.remove(songs[0].id) }
        compose.waitForIdle()
        assertNotSelecting()
    }

    @Test
    fun `salir de la pantalla descarta la seleccion`() {
        var onSongs by mutableStateOf(true)
        show { songMenu ->
            if (onSongs) {
                SongsRoute(
                    onSearch = {},
                    onSettings = {},
                    destinations = destinations,
                    viewModel = remember { SongsViewModel(library, FakeSettingsRepository(), player) },
                    songMenu = songMenu,
                )
            }
        }
        longPress(songs[0].title)

        onSongs = false
        compose.waitForIdle()
        onSongs = true
        compose.waitForIdle()

        compose.onNodeWithText(songs[0].title).assertExists()
        assertNotSelecting()
    }
}
