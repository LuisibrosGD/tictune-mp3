package app.tictune.ui.common

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/** `m:ss`, o `h:mm:ss` desde una hora (SPEC §4.1). */
fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0) / 1_000
    val hours = totalSeconds / 3_600
    val minutes = totalSeconds % 3_600 / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
    }
}

/** Hora de 12 horas como la escribe la SPEC: `3:30 p. m.`, igual en cualquier versión de Android. */
fun formatClockTime(time: LocalDateTime): String {
    val hour = (time.hour % 12).takeIf { it != 0 } ?: 12
    val suffix = if (time.hour < 12) "a. m." else "p. m."
    return String.format(Locale.ROOT, "%d:%02d %s", hour, time.minute, suffix)
}

sealed interface UpdatedDay {
    data object Today : UpdatedDay
    data object Yesterday : UpdatedDay
    data class On(val date: LocalDate) : UpdatedDay
}

fun updatedDay(epochMs: Long, clock: Clock): UpdatedDay {
    val date = Instant.ofEpochMilli(epochMs).atZone(clock.zone).toLocalDate()
    val today = LocalDate.now(clock)
    return when (date) {
        today -> UpdatedDay.Today
        today.minusDays(1) -> UpdatedDay.Yesterday
        else -> UpdatedDay.On(date)
    }
}
