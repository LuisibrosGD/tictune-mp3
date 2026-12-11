package app.tictune.ui.components

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkColorTest {

    @Test
    fun `vivid pixels outweigh a black border`() {
        val color = dominantColor(IntArray(8) { if (it < 4) 0xFF000000.toInt() else 0xFFFF0000.toInt() })!!

        assertTrue(color.red > 0.8f)
        assertEquals(0f, color.green)
    }

    @Test
    fun `transparent images give no color`() {
        assertNull(dominantColor(IntArray(4)))
        assertEquals(Color(0xFF204060), dominantColor(intArrayOf(0xFF204060.toInt())))
    }
}
