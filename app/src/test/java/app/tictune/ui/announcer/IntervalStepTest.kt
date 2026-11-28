package app.tictune.ui.announcer

import org.junit.Assert.assertEquals
import org.junit.Test

/** CA-11.5: la serie del selector es 1, 2, …, 9, 10, 15, 20, …, 180. */
class IntervalStepTest {

    private val series = (1..9).toList() + (10..180 step 5).toList()

    @Test
    fun `mas recorre la serie de 1 a 180`() {
        val visited = generateSequence(1) { nextInterval(it).takeIf { next -> next != it } }

        assertEquals(series, visited.toList())
    }

    @Test
    fun `menos recorre la serie de 180 a 1`() {
        val visited = generateSequence(180) { previousInterval(it).takeIf { next -> next != it } }

        assertEquals(series.reversed(), visited.toList())
    }

    @Test
    fun `de uno en uno hasta 10 y de cinco en cinco desde 10`() {
        assertEquals(10, nextInterval(9))
        assertEquals(15, nextInterval(10))
        assertEquals(9, previousInterval(10))
        assertEquals(10, previousInterval(15))
    }

    @Test
    fun `los topes son 1 y 180`() {
        assertEquals(1, previousInterval(1))
        assertEquals(180, nextInterval(180))
    }

    @Test
    fun `un valor fuera de la serie va al vecino de la serie`() {
        assertEquals(15, nextInterval(12))
        assertEquals(10, previousInterval(12))
        assertEquals(15, nextInterval(11))
        assertEquals(10, previousInterval(11))
        assertEquals(180, nextInterval(178))
        assertEquals(175, previousInterval(178))
    }
}
