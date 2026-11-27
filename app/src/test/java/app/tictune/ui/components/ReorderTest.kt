package app.tictune.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReorderTest {

    @Test
    fun `mover reubica un elemento sin perder los demas`() {
        assertEquals(listOf("b", "c", "a", "d"), listOf("a", "b", "c", "d").moved(0, 2))
        assertEquals(listOf("d", "a", "b", "c"), listOf("a", "b", "c", "d").moved(3, 0))
    }

    @Test
    fun `mover fuera de rango deja la lista igual`() {
        val list = listOf("a", "b")

        assertEquals(list, list.moved(0, 2))
        assertEquals(list, list.moved(-1, 0))
    }

    @Test
    fun `la fila arrastrada ocupa el hueco en el que cae su centro`() {
        val rows = listOf(RowBounds("a", 0, 60), RowBounds("b", 60, 60), RowBounds("c", 120, 60))

        assertEquals("a", rowUnder(rows, centerY = 20f)?.key)
        assertEquals("b", rowUnder(rows, centerY = 61f)?.key)
        assertEquals("c", rowUnder(rows, centerY = 179f)?.key)
    }

    @Test
    fun `fuera de las filas no hay destino`() {
        assertNull(rowUnder(listOf(RowBounds("d", 100, 60)), centerY = 20f))
    }
}
