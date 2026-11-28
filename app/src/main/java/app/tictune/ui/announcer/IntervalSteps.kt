package app.tictune.ui.announcer

private const val MIN_MINUTES = 1
private const val MAX_MINUTES = 180

/** Hasta aquí el selector va de minuto en minuto; a partir de aquí, en pasos de [LONG_STEP_MINUTES]. */
private const val FINE_UNTIL_MINUTES = 10
private const val LONG_STEP_MINUTES = 5

/**
 * El selector personalizado recorre 1, 2, …, 9, 10, 15, 20, …, 180 (SPEC §4.2, P11): fino donde un
 * minuto se nota y sin cientos de toques para llegar a 180. Un valor fuera de la serie salta a su
 * vecino.
 */
fun nextInterval(minutes: Int): Int {
    val next = if (minutes < FINE_UNTIL_MINUTES) {
        minutes + 1
    } else {
        (minutes / LONG_STEP_MINUTES + 1) * LONG_STEP_MINUTES
    }
    return next.coerceIn(MIN_MINUTES, MAX_MINUTES)
}

fun previousInterval(minutes: Int): Int {
    val previous = if (minutes <= FINE_UNTIL_MINUTES) {
        minutes - 1
    } else {
        (minutes - 1) / LONG_STEP_MINUTES * LONG_STEP_MINUTES
    }
    return previous.coerceIn(MIN_MINUTES, MAX_MINUTES)
}
