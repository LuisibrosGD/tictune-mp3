package app.tictune.ui.announcer

private const val STEP_MINUTES = 5
private const val MIN_MINUTES = 5
private const val MAX_MINUTES = 180

/** El selector personalizado va de 5 a 180 en pasos de 5 (SPEC §4.2, P11). */
fun nextInterval(minutes: Int): Int =
    ((minutes / STEP_MINUTES + 1) * STEP_MINUTES).coerceIn(MIN_MINUTES, MAX_MINUTES)

fun previousInterval(minutes: Int): Int =
    ((minutes - 1) / STEP_MINUTES * STEP_MINUTES).coerceIn(MIN_MINUTES, MAX_MINUTES)
