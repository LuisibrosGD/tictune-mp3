package app.tictune.timeannouncer

import java.time.LocalTime
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Comprobaciones que no son una fila concreta de la tabla de SPEC §5.3. */
class TimePhraseTest {

    @Test
    fun `timePhrase con un Random fijo siempre devuelve una de las frases validas`() {
        val random = Random(20261127)

        TimePhraseVectorsTest.vectors.forEach { vector ->
            repeat(50) {
                assertTrue(
                    "frase inesperada para ${vector.time}",
                    timePhrase(vector.time, random) in vector.phrases,
                )
            }
        }
    }

    @Test
    fun `a lo largo de varios anuncios aparecen todas las variantes`() {
        val random = Random(4242)
        val seen = (1..240).mapTo(mutableSetOf()) { timePhrase(LocalTime.of(0, 45), random) }

        assertEquals(timePhrases(LocalTime.of(0, 45)).toSet(), seen)
    }

    @Test
    fun `los minutos se dicen en palabras`() {
        val expected = mapOf(
            21 to "veintiuno",
            22 to "veintidós",
            23 to "veintitrés",
            26 to "veintiséis",
            30 to "treinta",
            31 to "treinta y uno",
            40 to "cuarenta",
            41 to "cuarenta y uno",
            50 to "cincuenta",
            59 to "cincuenta y nueve",
        )

        expected.forEach { (minute, words) ->
            assertEquals(
                "Son las tres y $words de la tarde",
                timePhrases(LocalTime.of(15, minute)).first(),
            )
        }
    }

    @Test
    fun `la hora se trunca al minuto`() {
        assertEquals(timePhrases(LocalTime.of(15, 30)), timePhrases(LocalTime.of(15, 30, 45)))
        assertEquals(listOf("Es medianoche"), timePhrases(LocalTime.of(0, 0, 59)))
    }
}
