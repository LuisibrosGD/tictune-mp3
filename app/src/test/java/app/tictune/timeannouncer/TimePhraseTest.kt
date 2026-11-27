package app.tictune.timeannouncer

import java.time.LocalTime
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimePhraseTest {

    private data class Vector(val time: LocalTime, val phrases: List<String>)

    /** Las 24 filas de SPEC §5.3. La primera frase de cada fila es siempre la literal. */
    private val vectors = listOf(
        Vector(LocalTime.of(0, 0), listOf("Es medianoche")),
        Vector(LocalTime.of(0, 15), listOf("Son las doce y quince de la madrugada")),
        Vector(
            LocalTime.of(0, 30),
            listOf("Son las doce y treinta de la madrugada", "Son las doce y media de la madrugada"),
        ),
        Vector(
            LocalTime.of(0, 45),
            listOf(
                "Son las doce y cuarenta y cinco de la madrugada",
                "Faltan quince para la una de la madrugada",
                "Falta un cuarto para la una de la madrugada",
            ),
        ),
        Vector(LocalTime.of(1, 0), listOf("Es la una en punto de la madrugada")),
        Vector(LocalTime.of(1, 1), listOf("Es la una y uno de la madrugada")),
        Vector(
            LocalTime.of(5, 50),
            listOf("Son las cinco y cincuenta de la madrugada", "Faltan diez para las seis de la mañana"),
        ),
        Vector(LocalTime.of(6, 0), listOf("Son las seis en punto de la mañana")),
        Vector(LocalTime.of(9, 21), listOf("Son las nueve y veintiuno de la mañana")),
        Vector(LocalTime.of(10, 39), listOf("Son las diez y treinta y nueve de la mañana")),
        Vector(
            LocalTime.of(10, 40),
            listOf("Son las diez y cuarenta de la mañana", "Faltan veinte para las once de la mañana"),
        ),
        Vector(
            LocalTime.of(11, 45),
            listOf(
                "Son las once y cuarenta y cinco de la mañana",
                "Faltan quince para el mediodía",
                "Falta un cuarto para el mediodía",
            ),
        ),
        Vector(
            LocalTime.of(11, 59),
            listOf("Son las once y cincuenta y nueve de la mañana", "Falta un minuto para el mediodía"),
        ),
        Vector(LocalTime.of(12, 0), listOf("Es mediodía")),
        Vector(LocalTime.of(12, 1), listOf("Son las doce y uno de la tarde")),
        Vector(
            LocalTime.of(12, 50),
            listOf("Son las doce y cincuenta de la tarde", "Faltan diez para la una de la tarde"),
        ),
        Vector(
            LocalTime.of(13, 30),
            listOf("Es la una y treinta de la tarde", "Es la una y media de la tarde"),
        ),
        Vector(LocalTime.of(15, 15), listOf("Son las tres y quince de la tarde")),
        Vector(
            LocalTime.of(15, 30),
            listOf("Son las tres y treinta de la tarde", "Son las tres y media de la tarde"),
        ),
        Vector(
            LocalTime.of(16, 50),
            listOf("Son las cuatro y cincuenta de la tarde", "Faltan diez para las cinco de la tarde"),
        ),
        Vector(
            LocalTime.of(19, 45),
            listOf(
                "Son las siete y cuarenta y cinco de la tarde",
                "Faltan quince para las ocho de la noche",
                "Falta un cuarto para las ocho de la noche",
            ),
        ),
        Vector(LocalTime.of(20, 0), listOf("Son las ocho en punto de la noche")),
        Vector(LocalTime.of(23, 39), listOf("Son las once y treinta y nueve de la noche")),
        Vector(
            LocalTime.of(23, 55),
            listOf("Son las once y cincuenta y cinco de la noche", "Faltan cinco para la medianoche"),
        ),
    )

    @Test
    fun `timePhrases devuelve exactamente el conjunto de frases de SPEC 5_3`() {
        vectors.forEach { vector ->
            val phrases = timePhrases(vector.time)

            assertEquals("conjunto de ${vector.time}", vector.phrases.toSet(), phrases.toSet())
            assertEquals("la primera frase es la literal de ${vector.time}", vector.phrases.first(), phrases.first())
            assertEquals("sin repetidas en ${vector.time}", phrases.size, phrases.distinct().size)
        }
    }

    @Test
    fun `timePhrase con un Random fijo siempre devuelve una de las frases validas`() {
        val random = Random(20261127)

        vectors.forEach { vector ->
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
