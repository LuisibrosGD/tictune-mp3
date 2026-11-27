package app.tictune.timeannouncer

import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Un test por cada fila de la tabla de SPEC §5.3 (24 casos). `Parameterized` los ejecuta por
 * separado: un fallo no esconde las filas siguientes y el nombre dice cuál es.
 */
@RunWith(Parameterized::class)
class TimePhraseVectorsTest(
    private val label: String,
    private val vector: Vector,
) {

    data class Vector(val time: LocalTime, val phrases: List<String>)

    companion object {
        /** Las 24 filas de SPEC §5.3. La primera frase de cada fila es siempre la literal. */
        val vectors = listOf(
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

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun rows(): List<Array<Any>> = vectors.map { arrayOf(it.time.toString(), it) }
    }

    @Test
    fun `devuelve exactamente el conjunto de frases de la fila`() {
        val actual = timePhrases(vector.time)

        assertEquals(vector.phrases.toSet(), actual.toSet())
        assertEquals("la primera frase es la literal", vector.phrases.first(), actual.first())
        assertEquals("sin repetidas", actual.size, actual.distinct().size)
    }
}
