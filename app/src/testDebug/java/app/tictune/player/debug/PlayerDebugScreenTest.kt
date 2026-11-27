package app.tictune.player.debug

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.tictune.core.fake.FakePlayerController
import app.tictune.core.model.RepeatMode
import app.tictune.core.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h900dp")
class PlayerDebugScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val player = FakePlayerController()
    private val songs = listOf("Uno", "Dos", "Tres").mapIndexed { index, title ->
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

    private fun showScreen() = compose.setContent {
        PlayerDebugScreen(player = player, songs = songs, hasPermission = true, onRequestPermission = {})
    }

    private fun queueTitles() = player.queue.value.map { it.song.title }

    @Test
    fun `tapping a song plays the visible list from it`() {
        showScreen()

        compose.onNode(hasText("Dos") and hasClickAction()).performClick()

        assertEquals(listOf("Uno", "Dos", "Tres"), queueTitles())
        assertEquals(1, player.playbackState.value.currentIndex)
    }

    @Test
    fun `the controls drive play pause skip shuffle and repeat`() {
        player.playSongs(songs)
        showScreen()

        compose.onNodeWithContentDescription("Pausa").performClick()
        assertFalse(player.playbackState.value.isPlaying)
        compose.onNodeWithContentDescription("Reproducir").performClick()
        assertTrue(player.playbackState.value.isPlaying)

        compose.onNodeWithContentDescription("Siguiente").performClick()
        assertEquals(1, player.playbackState.value.currentIndex)
        compose.onNodeWithContentDescription("Anterior").performClick()
        assertEquals(0, player.playbackState.value.currentIndex)

        compose.onNodeWithText("Aleatorio: no").performClick()
        assertTrue(player.playbackState.value.shuffleEnabled)
        compose.onNodeWithText("Repetir: apagado").performClick()
        assertEquals(RepeatMode.ALL, player.playbackState.value.repeatMode)
        compose.onNodeWithText("Repetir: todo").performClick()
        assertEquals(RepeatMode.ONE, player.playbackState.value.repeatMode)
        compose.onNodeWithText("Repetir: una").performClick()
        assertEquals(RepeatMode.OFF, player.playbackState.value.repeatMode)
    }

    @Test
    fun `the queue tab reorders and removes entries`() {
        player.playSongs(songs)
        showScreen()
        compose.onNodeWithText("Cola (3)").performClick()

        compose.onNodeWithContentDescription("Subir Tres").performClick()
        assertEquals(listOf("Uno", "Tres", "Dos"), queueTitles())
        compose.onNodeWithContentDescription("Bajar Uno").performClick()
        assertEquals(listOf("Tres", "Uno", "Dos"), queueTitles())
        compose.onNodeWithContentDescription("Quitar Uno").performClick()
        assertEquals(listOf("Tres", "Dos"), queueTitles())

        compose.onNode(hasText("Dos", substring = true) and hasClickAction()).performClick()
        assertEquals(1, player.playbackState.value.currentIndex)
    }
}
