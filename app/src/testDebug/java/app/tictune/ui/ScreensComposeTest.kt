package app.tictune.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.tictune.core.model.SongSort
import app.tictune.ui.common.AnnouncerIndicator
import app.tictune.ui.common.LocalMessages
import app.tictune.ui.common.Messages
import app.tictune.ui.components.ClockChip
import app.tictune.ui.components.PlaylistNameDialog
import app.tictune.ui.songs.SongsScreen
import app.tictune.ui.songs.SongsUiState
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
// Sin ancho fijo: con `w360dp` Robolectric agota la memoria al abrir un campo de texto en un diálogo.
@Config(sdk = [34], qualifiers = "h800dp")
class ScreensComposeTest {

    @get:Rule
    val compose = createComposeRule()

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        val messages = Messages(SnackbarHostState(), rememberCoroutineScope())
        CompositionLocalProvider(LocalMessages provides messages, content = content)
    }

    @Test
    fun `Canciones vacia lo explica y permite reescanear`() {
        var rescans = 0
        show {
            SongsScreen(
                state = SongsUiState.Empty(SongSort.TITLE),
                onSearch = {}, onSettings = {}, onSortSelected = {}, onSongClick = {},
                onSongMenu = {}, onShuffleAll = {}, onRescan = { rescans++ },
            )
        }

        compose.onNodeWithText("No encontramos música en tu teléfono").assertExists()
        compose.onNodeWithContentDescription("Aleatorio todo").assertDoesNotExist()
        compose.onNodeWithText("Reescanear").performClick()

        assertEquals(1, rescans)
    }

    @Test
    fun `el indicador del reloj muestra sus cuatro textos y se puede tocar`() {
        var indicator by mutableStateOf<AnnouncerIndicator>(
            AnnouncerIndicator.Next(LocalDateTime.of(2026, 11, 27, 15, 30)),
        )
        var clicks = 0
        show { ClockChip(indicator, onClick = { clicks++ }) }

        compose.onNodeWithText("Próximo anuncio 3:30 p. m.").performClick()
        indicator = AnnouncerIndicator.Paused
        compose.onNodeWithText("Decir la hora: en pausa").performClick()
        indicator = AnnouncerIndicator.Off
        compose.onNodeWithText("Decir la hora: apagado").performClick()
        indicator = AnnouncerIndicator.MissingVoice
        compose.onNodeWithText("Decir la hora: falta la voz").performClick()

        assertEquals(4, clicks)
    }

    @Test
    fun `no se puede crear una playlist con el nombre en blanco`() {
        var created: String? = null
        show {
            PlaylistNameDialog(
                title = "Nueva playlist",
                confirmLabel = "Crear",
                onConfirm = { created = it },
                onDismiss = {},
            )
        }

        compose.onNodeWithText("Crear").assertIsNotEnabled()
        compose.onNodeWithText("Nombre").performTextInput("   ")
        compose.onNodeWithText("Crear").assertIsNotEnabled()
        compose.onNodeWithText("Nombre").performTextInput("Verano")
        compose.onNodeWithText("Crear").assertIsEnabled().performClick()

        assertEquals("   Verano", created)
    }
}
