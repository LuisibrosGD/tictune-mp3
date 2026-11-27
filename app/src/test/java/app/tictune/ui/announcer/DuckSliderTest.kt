package app.tictune.ui.announcer

import org.junit.Assert.assertEquals
import org.junit.Test

class DuckSliderTest {

    @Test
    fun `un poco deja el 80 por ciento y mucho el 10`() {
        assertEquals(0.8f, duckLevel(0f), 0.001f)
        assertEquals(0.1f, duckLevel(1f), 0.001f)
    }

    @Test
    fun `la posicion es la inversa del nivel guardado`() {
        assertEquals(0f, duckPosition(0.8f), 0.001f)
        assertEquals(1f, duckPosition(0.1f), 0.001f)
        assertEquals(0.3f, duckLevel(duckPosition(0.3f)), 0.001f)
    }
}
