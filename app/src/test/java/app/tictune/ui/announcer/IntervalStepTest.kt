package app.tictune.ui.announcer

import org.junit.Assert.assertEquals
import org.junit.Test

class IntervalStepTest {

    @Test
    fun `sube de cinco en cinco hasta 180`() {
        assertEquals(35, nextInterval(30))
        assertEquals(180, nextInterval(175))
        assertEquals(180, nextInterval(180))
    }

    @Test
    fun `baja de cinco en cinco hasta 5`() {
        assertEquals(25, previousInterval(30))
        assertEquals(5, previousInterval(10))
        assertEquals(5, previousInterval(5))
    }

    @Test
    fun `desde un valor suelto salta al multiplo de cinco`() {
        assertEquals(5, nextInterval(1))
        assertEquals(10, nextInterval(7))
        assertEquals(5, previousInterval(7))
        assertEquals(5, previousInterval(1))
    }
}
