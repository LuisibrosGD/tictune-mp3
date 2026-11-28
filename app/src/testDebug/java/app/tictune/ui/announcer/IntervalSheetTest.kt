package app.tictune.ui.announcer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.tictune.ui.preview.TicTunePreview
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** La hoja «Intervalo» de P11: presets 15, 30 y 60, y Personalizado de 1 a 180 minutos (CA-11.5). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "h800dp")
class IntervalSheetTest {

    @get:Rule
    val compose = createComposeRule()

    private var minutes by mutableIntStateOf(30)

    private fun show(initial: Int = 30) {
        minutes = initial
        compose.setContent {
            TicTunePreview { IntervalOptions(minutes, onChange = { minutes = it }) }
        }
    }

    private fun tap(description: String) {
        compose.onNodeWithContentDescription(description).performScrollTo().performClick()
        compose.waitForIdle()
    }

    @Test
    fun `los presets son 15 30 y 60 sin el de un minuto`() {
        show()

        compose.onNodeWithText("15 minutos").assertExists()
        compose.onNodeWithText("30 minutos").assertExists()
        compose.onNodeWithText("60 minutos").assertExists()
        compose.onNodeWithText("1 minuto").assertDoesNotExist()
        compose.onNodeWithText("Minutos (1–180)").assertExists()
    }

    @Test
    fun `Personalizado baja hasta 1 minuto`() {
        show(initial = 3)

        tap("Menos minutos")
        tap("Menos minutos")
        tap("Menos minutos")

        assertEquals(1, minutes)
        compose.onNodeWithText("1 min").assertExists()
    }

    @Test
    fun `pasar por un preset con los botones no sale de Personalizado`() {
        show(initial = 10)

        tap("Más minutos")
        tap("Más minutos")

        assertEquals(20, minutes)
    }
}
