package app.tictune.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import app.tictune.core.model.AppPalette
import app.tictune.core.model.RepeatMode
import app.tictune.core.model.ThemeMode
import app.tictune.ui.common.AnnouncerIndicator
import app.tictune.ui.player.PlayerActions
import app.tictune.ui.player.PlayerScreen
import app.tictune.ui.player.PlayerUiState
import app.tictune.ui.preview.PreviewData
import app.tictune.ui.theme.TicTuneTheme
import app.tictune.ui.theme.colorSchemeFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Material 3 ensancha 10 dp por lado los límites semánticos de su `Slider`. */
private const val SemanticsOutsetDp = 10

/** La barra de progreso de P9: círculo que avanza, se arrastra y se anuncia. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "h800dp")
class PlayerSeekBarTest {

    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf(
        PlayerUiState.Content(
            song = PreviewData.songs.first(),
            isPlaying = true,
            positionMs = 50_000,
            durationMs = 200_000,
            shuffleEnabled = false,
            repeatMode = RepeatMode.OFF,
            indicator = AnnouncerIndicator.Off,
        ),
    )
    private var palette by mutableStateOf(AppPalette.COBRE)
    private var theme by mutableStateOf(ThemeMode.LIGHT)
    private val seeks = mutableListOf<Long>()

    private fun show() = compose.setContent {
        TicTuneTheme(palette, theme) {
            PlayerScreen(state, PlayerActions(onSeek = { seeks += it }))
        }
    }

    private fun bar() = compose.onNodeWithContentDescription("Posición de la canción")

    private val duration = 200_000f

    /**
     * Dónde está el círculo, de 0 a 1, o `null` si no se ve con [color]. Se mira justo encima y
     * justo debajo de la pista (4 dp), donde solo puede pintar el círculo.
     */
    private fun thumbFraction(color: Color = primary()): Float? {
        compose.waitForIdle()
        val pixels = bar().captureToImage().toPixelMap()
        val density = compose.density.density
        val centers = listOf(-5, 5).map { dy ->
            val y = pixels.height / 2 + (dy * density).toInt()
            val painted = (0 until pixels.width).filter { pixels[it, y].toArgb() == color.toArgb() }
            if (painted.isEmpty()) return null
            (painted.first() + painted.last()) / 2f
        }
        val outset = SemanticsOutsetDp * density
        val thumbWidth = 2 * density
        return (centers.average().toFloat() - outset - thumbWidth / 2) /
            (pixels.width - 2 * outset - thumbWidth)
    }

    /** La coordenada x, dentro del nodo, que corresponde al avance [fraction]. */
    private fun TouchInjectionScope.at(fraction: Float): Offset {
        val start = (SemanticsOutsetDp + 1).dp.toPx()
        return Offset(start + fraction * (width - 2 * start), centerY)
    }

    private fun primary(): Color = colorSchemeFor(palette, theme == ThemeMode.DARK).primary

    private fun assertThumbAt(expected: Float, message: String = "") {
        val found = thumbFraction()
        assertNotNull("$message sin círculo", found)
        assertEquals(message, expected, found!!, 0.01f)
    }

    @Test
    fun `en reposo hay un circulo y avanza con la cancion`() {
        state = state.copy(isPlaying = false)
        show()

        assertThumbAt(0.25f)

        state = state.copy(isPlaying = true, positionMs = 150_000)

        assertThumbAt(0.75f)
    }

    @Test
    fun `el circulo usa el color de la paleta activa en claro y en oscuro`() {
        show()
        AppPalette.entries.forEach { next ->
            listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
                palette = next
                theme = mode

                assertThumbAt(0.25f, "$next $mode")
            }
        }
    }

    @Test
    fun `arrastrar el circulo mueve el tiempo y busca solo al soltar`() {
        show()

        bar().performTouchInput {
            down(at(0.25f))
            moveTo(at(0.5f))
            moveTo(at(0.75f))
        }
        compose.waitForIdle()
        assertEquals(emptyList<Long>(), seeks)
        val dragged = thumbFraction()!!
        assertTrue("el círculo no siguió al dedo: $dragged", dragged > 0.6f)

        // La posición que llega del reproductor no mueve el círculo mientras se arrastra.
        state = state.copy(positionMs = 55_000)
        assertThumbAt(dragged)

        bar().performTouchInput { up() }
        compose.waitForIdle()

        assertEquals(1, seeks.size)
        assertEquals(dragged * duration, seeks.single().toFloat(), 0.01f * duration)
    }

    @Test
    fun `el lector de pantalla oye la posicion y el total`() {
        show()

        bar().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "0:50 de 3:20"))
        bar().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
    }

    @Test
    fun `tocar la pista busca una sola vez`() {
        show()

        // Cerca del borde de arriba: la zona táctil es toda la altura.
        bar().performTouchInput { click(Offset(at(0.75f).x, 2.dp.toPx())) }
        compose.waitForIdle()

        assertEquals(1, seeks.size)
        assertEquals(0.75f * duration, seeks.single().toFloat(), 0.01f * duration)
    }

    @Test
    fun `la zona tactil mide al menos 48 dp de alto`() {
        show()

        bar().assertIsEnabled().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `sin duracion conocida la barra esta deshabilitada y no busca`() {
        state = state.copy(positionMs = 0, durationMs = 0)
        show()

        bar().assertIsNotEnabled()
        bar().performTouchInput { click(Offset(width * 0.75f, centerY)) }
        bar().performTouchInput { swipeRight() }
        compose.waitForIdle()

        assertEquals(emptyList<Long>(), seeks)
    }
}
