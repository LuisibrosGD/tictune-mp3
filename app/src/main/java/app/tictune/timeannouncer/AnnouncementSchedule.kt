package app.tictune.timeannouncer

import java.time.Duration
import java.time.LocalDateTime

/**
 * Primer múltiplo del intervalo **estrictamente posterior** a `now`, contado desde las 00:00 del día.
 * Al llegar a medianoche la cuenta vuelve a empezar: 25 min da 23:45 y luego 00:00, no 00:10.
 */
fun nextAligned(now: LocalDateTime, intervalMinutes: Int): LocalDateTime {
    require(intervalMinutes > 0) { "El intervalo debe ser positivo" }
    val midnight = now.toLocalDate().atStartOfDay()
    val elapsedMinutes = Duration.between(midnight, now).toMinutes()
    val nextMultiple = (elapsedMinutes / intervalMinutes + 1) * intervalMinutes
    val candidate = midnight.plusMinutes(nextMultiple)
    return if (candidate.toLocalDate() == midnight.toLocalDate()) candidate else midnight.plusDays(1)
}

/**
 * Cuenta de minutos de música del modo no alineado: solo avanza mientras suena, pausar la congela
 * y [reset] (al anunciar, al cambiar ajustes o al detener el servicio) vuelve al intervalo completo.
 * No lee ningún reloj: cada operación recibe el instante en milisegundos.
 */
class MusicTimeAccount {

    private var elapsedMs: Long = 0L
    private var playingSinceMs: Long? = null

    fun setPlaying(isPlaying: Boolean, nowEpochMs: Long) {
        val since = playingSinceMs
        when {
            isPlaying && since == null -> playingSinceMs = nowEpochMs
            !isPlaying && since != null -> {
                elapsedMs += (nowEpochMs - since).coerceAtLeast(0L)
                playingSinceMs = null
            }
        }
    }

    fun elapsedMs(nowEpochMs: Long): Long =
        elapsedMs + (playingSinceMs?.let { (nowEpochMs - it).coerceAtLeast(0L) } ?: 0L)

    /** Lo que falta de música para el anuncio; 0 cuando el intervalo ya se cumplió. */
    fun remainingMs(nowEpochMs: Long, intervalMinutes: Int): Long =
        (intervalMinutes * 60_000L - elapsedMs(nowEpochMs)).coerceAtLeast(0L)

    fun reset(nowEpochMs: Long) {
        elapsedMs = 0L
        if (playingSinceMs != null) {
            playingSinceMs = nowEpochMs
        }
    }
}
