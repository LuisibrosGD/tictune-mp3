package app.tictune.timeannouncer.debug

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.tictune.core.fake.FakePlayerController
import app.tictune.core.fake.FakeTimeAnnouncer
import app.tictune.core.model.AnnouncerSettings
import app.tictune.core.model.AnnouncerStatus
import app.tictune.core.model.AppSettings
import app.tictune.core.model.Song
import app.tictune.core.model.TtsState
import app.tictune.core.model.TtsVoice
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h900dp")
class AnnouncerDebugScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val songs = listOf("Uno", "Dos").mapIndexed { index, title ->
        Song(
            id = index + 1L,
            title = title,
            artist = "Artista",
            artistId = 1L,
            album = "Álbum",
            albumId = 1L,
            durationMs = 125_000L,
            uri = "content://media/external/audio/media/${index + 1}",
            artworkUri = null,
            trackNumber = index + 1,
            dateAddedEpochSec = 0L,
            folder = "Music/",
        )
    }

    private val player = FakePlayerController()
    private val announcer = FakeTimeAnnouncer()
    private var settings = AppSettings()
    private val updates = mutableListOf<AnnouncerSettings>()

    private fun showScreen(
        status: AnnouncerStatus = AnnouncerStatus(ttsState = TtsState.READY),
        voices: List<TtsVoice> = emptyList(),
    ) = compose.setContent {
        AnnouncerDebugScreen(
            player = player,
            timeAnnouncer = announcer,
            settings = settings,
            status = status,
            voices = voices,
            songs = songs,
            hasPermission = true,
            onRequestPermission = {},
            onUpdateAnnouncer = { transform ->
                settings = settings.copy(announcer = transform(settings.announcer))
                updates += settings.announcer
            },
        )
    }

    @Test
    fun `aleatorio todo empieza a sonar la biblioteca`() {
        showScreen()

        compose.onNode(hasText("Aleatorio todo", substring = true) and hasClickAction()).performClick()

        assertEquals(setOf(1L, 2L), player.queue.value.map { it.song.id }.toSet())
    }

    @Test
    fun `el interruptor guarda el cambio de activado`() {
        showScreen()

        compose.onNode(hasText("Decir la hora") and isToggleable()).performClick()

        assertTrue(updates.last().enabled)
    }

    @Test
    fun `el intervalo 1 min se puede fijar para la prueba del dueno`() {
        showScreen()

        compose.onNode(hasText("1") and hasClickAction()).performClick()

        assertEquals(1, updates.last().intervalMinutes)
    }

    @Test
    fun `alinear al reloj se puede apagar`() {
        showScreen()

        compose.onNode(hasText("Alinear al reloj") and isToggleable()).performClick()

        assertEquals(false, updates.last().alignToClock)
    }

    @Test
    fun `probar dice la hora actual`() {
        showScreen()

        compose.onNodeWithText("Probar").performClick()

        compose.waitForIdle()
        compose.onNodeWithText("Hablando").assertExists()
    }

    @Test
    fun `el estado muestra el proximo anuncio`() {
        showScreen(
            status = AnnouncerStatus(
                enabled = true,
                isPlaying = true,
                nextAnnouncementAt = LocalDateTime.of(2026, 11, 27, 15, 30),
                ttsState = TtsState.READY,
            ),
        )

        compose.onNodeWithText("Próximo anuncio: 15:30:00").assertExists()
    }
}
