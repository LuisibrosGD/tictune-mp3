package app.tictune.timeannouncer

import java.time.LocalTime
import kotlin.random.Random

/** Todas las frases válidas para esa hora (truncada al minuto). La primera es siempre la literal. */
fun timePhrases(time: LocalTime): List<String> {
    val hour = time.hour
    val minute = time.minute
    if (hour == 0 && minute == 0) return listOf(MIDNIGHT)
    if (hour == 12 && minute == 0) return listOf(NOON)

    val hourInWords = hourWords(hour)
    val isOne = hour % 12 == 1
    val subject = if (isOne) "Es la" else "Son las"
    val literal = if (minute == 0) {
        "$subject $hourInWords en punto ${dayPart(hour)}"
    } else {
        "$subject $hourInWords y ${minuteWords(minute)} ${dayPart(hour)}"
    }

    val phrases = mutableListOf(literal)
    if (minute == 30) {
        phrases += "$subject $hourInWords y media ${dayPart(hour)}"
    }
    val minutesToNextHour = 60 - minute
    if (minute >= 40) {
        val verb = if (minutesToNextHour == 1) {
            "Falta un minuto"
        } else {
            "Faltan ${minuteWords(minutesToNextHour)}"
        }
        phrases += "$verb para ${nextHourPhrase(hour)}"
    }
    if (minute == 45) {
        phrases += "Falta un cuarto para ${nextHourPhrase(hour)}"
    }
    return phrases
}

/** Una de timePhrases(time), elegida con `random` (inyectable para tests). */
fun timePhrase(time: LocalTime, random: Random = Random.Default): String {
    val phrases = timePhrases(time)
    return phrases[random.nextInt(phrases.size)]
}

private const val MIDNIGHT = "Es medianoche"
private const val NOON = "Es mediodía"

private val UNIT_WORDS = listOf(
    "cero", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve",
    "diez", "once", "doce", "trece", "catorce", "quince", "dieciséis", "diecisiete",
    "dieciocho", "diecinueve", "veinte",
)

private val TWENTY_WORDS = mapOf(
    21 to "veintiuno",
    22 to "veintidós",
    23 to "veintitrés",
    24 to "veinticuatro",
    25 to "veinticinco",
    26 to "veintiséis",
    27 to "veintisiete",
    28 to "veintiocho",
    29 to "veintinueve",
)

/** Hora en palabras de 12 h: 0 y 12 son "doce". */
private val HOUR_WORDS = listOf(
    "doce", "una", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "once",
)

private fun hourWords(hour: Int): String = HOUR_WORDS[hour % 12]

/** Números del 1 al 59 en palabras, como los pide SPEC §5.3. */
private fun minuteWords(minute: Int): String = when {
    minute <= 20 -> UNIT_WORDS[minute]
    minute <= 29 -> TWENTY_WORDS.getValue(minute)
    minute == 30 -> "treinta"
    minute < 40 -> "treinta y ${UNIT_WORDS[minute - 30]}"
    minute == 40 -> "cuarenta"
    minute < 50 -> "cuarenta y ${UNIT_WORDS[minute - 40]}"
    minute == 50 -> "cincuenta"
    else -> "cincuenta y ${UNIT_WORDS[minute - 50]}"
}

private fun dayPart(hour: Int): String = when (hour) {
    in 0..5 -> "de la madrugada"
    in 6..11 -> "de la mañana"
    in 12..19 -> "de la tarde"
    else -> "de la noche"
}

/** "la una de la madrugada", "las seis de la mañana", "el mediodía", "la medianoche". */
private fun nextHourPhrase(hour: Int): String {
    val arrival = (hour + 1) % 24
    return when (arrival) {
        0 -> "la medianoche"
        12 -> "el mediodía"
        else -> {
            val article = if (arrival % 12 == 1) "la" else "las"
            "$article ${hourWords(arrival)} ${dayPart(arrival)}"
        }
    }
}
