package app.tictune.timeannouncer

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class AnnouncementScheduleTest {

    @Test
    fun `nextAligned devuelve el primer multiplo estrictamente posterior`() {
        assertEquals(
            LocalDateTime.of(2026, 11, 27, 10, 15),
            nextAligned(LocalDateTime.of(2026, 11, 27, 10, 14, 50), intervalMinutes = 15),
        )
        // Justo sobre un múltiplo: ese no cuenta.
        assertEquals(
            LocalDateTime.of(2026, 11, 27, 10, 30),
            nextAligned(LocalDateTime.of(2026, 11, 27, 10, 15, 0, 0), intervalMinutes = 15),
        )
        assertEquals(
            LocalDateTime.of(2026, 11, 27, 10, 30),
            nextAligned(LocalDateTime.of(2026, 11, 27, 10, 15), intervalMinutes = 30),
        )
    }

    @Test
    fun `nextAligned respeta los intervalos del SPEC`() {
        val now = LocalDateTime.of(2026, 11, 27, 10, 7)

        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 15), nextAligned(now, 15))
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 30), nextAligned(now, 30))
        assertEquals(LocalDateTime.of(2026, 11, 27, 11, 0), nextAligned(now, 60))
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 20), nextAligned(now, 20))
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 30), nextAligned(now, 45))
    }

    @Test
    fun `nextAligned vuelve a empezar en medianoche`() {
        assertEquals(
            LocalDateTime.of(2026, 11, 28, 0, 0),
            nextAligned(LocalDateTime.of(2026, 11, 27, 23, 59, 30), intervalMinutes = 15),
        )
        // SPEC 5.1 regla 2: con 25 min, ...23:20, 23:45, 00:00.
        assertEquals(
            LocalDateTime.of(2026, 11, 27, 23, 45),
            nextAligned(LocalDateTime.of(2026, 11, 27, 23, 20), intervalMinutes = 25),
        )
        assertEquals(
            LocalDateTime.of(2026, 11, 28, 0, 0),
            nextAligned(LocalDateTime.of(2026, 11, 27, 23, 45), intervalMinutes = 25),
        )
    }

    @Test
    fun `nextAligned con intervalos que no dividen la hora se ancla a medianoche`() {
        // 4 min: 00:00, 00:04, ... 10:05 -> 10:08.
        assertEquals(
            LocalDateTime.of(2026, 11, 27, 10, 8),
            nextAligned(LocalDateTime.of(2026, 11, 27, 10, 5), intervalMinutes = 4),
        )
        // 7 min: 00:00, 00:07, ... 23:57 -> el siguiente es 00:00 del día siguiente.
        assertEquals(
            LocalDateTime.of(2026, 11, 28, 0, 0),
            nextAligned(LocalDateTime.of(2026, 11, 27, 23, 57), intervalMinutes = 7),
        )
        // 90 min: 00:00, 01:30, 03:00 ...
        assertEquals(
            LocalDateTime.of(2026, 11, 27, 12, 0),
            nextAligned(LocalDateTime.of(2026, 11, 27, 10, 31), intervalMinutes = 90),
        )
        assertEquals(
            LocalDateTime.of(2026, 11, 28, 0, 0),
            nextAligned(LocalDateTime.of(2026, 11, 27, 22, 31), intervalMinutes = 90),
        )
    }

    @Test
    fun `nextAligned a 1 min cae en el siguiente minuto en punto tambien a medianoche`() {
        assertEquals(
            LocalDateTime.of(2026, 11, 27, 10, 8),
            nextAligned(LocalDateTime.of(2026, 11, 27, 10, 7, 59, 999_000_000), intervalMinutes = 1),
        )
        assertEquals(
            LocalDateTime.of(2026, 11, 27, 10, 9),
            nextAligned(LocalDateTime.of(2026, 11, 27, 10, 8), intervalMinutes = 1),
        )
        assertEquals(
            LocalDateTime.of(2026, 11, 28, 0, 0),
            nextAligned(LocalDateTime.of(2026, 11, 27, 23, 59), intervalMinutes = 1),
        )
    }

    @Test
    fun `nextAligned trunca a segundos`() {
        val next = nextAligned(LocalDateTime.of(2026, 11, 27, 10, 14, 59, 999_000_000), intervalMinutes = 15)

        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 15), next)
        assertEquals(0, next.second)
        assertEquals(0, next.nano)
    }

    @Test
    fun `caer justo en un multiplo no lo cuenta y sigue con el siguiente`() {
        // SPEC 5.1 regla 2: si al reanudar se cae justo en un múltiplo, ese no cuenta.
        assertEquals(
            LocalDateTime.of(2026, 11, 27, 10, 30),
            nextAligned(LocalDateTime.of(2026, 11, 27, 10, 15, 0, 0), intervalMinutes = 15),
        )
        assertEquals(
            LocalDateTime.of(2026, 11, 28, 0, 15),
            nextAligned(LocalDateTime.of(2026, 11, 28, 0, 0, 0, 0), intervalMinutes = 15),
        )
    }

    @Test
    fun `la cuenta de minutos de musica se congela en pausa y reinicia al detener`() {
        val account = MusicTimeAccount()
        val t0 = 1_000_000L

        account.setPlaying(isPlaying = true, nowEpochMs = t0)
        assertEquals(0L, account.elapsedMs(t0))
        assertEquals(30 * 60_000L, account.remainingMs(t0, intervalMinutes = 30))

        // Suena 20 min, pausa 1 h, vuelve a sonar 10 min: habla al completar los 30.
        account.setPlaying(isPlaying = false, nowEpochMs = t0 + 20 * 60_000L)
        assertEquals(20 * 60_000L, account.elapsedMs(t0 + 80 * 60_000L))
        assertEquals(10 * 60_000L, account.remainingMs(t0 + 80 * 60_000L, intervalMinutes = 30))

        account.setPlaying(isPlaying = true, nowEpochMs = t0 + 80 * 60_000L)
        assertEquals(30 * 60_000L, account.elapsedMs(t0 + 90 * 60_000L))
        assertEquals(0L, account.remainingMs(t0 + 90 * 60_000L, intervalMinutes = 30))

        // Detener reinicia la cuenta al intervalo completo.
        account.reset(t0 + 90 * 60_000L)
        assertEquals(0L, account.elapsedMs(t0 + 90 * 60_000L))
        assertEquals(30 * 60_000L, account.remainingMs(t0 + 90 * 60_000L, intervalMinutes = 30))
    }

    @Test
    fun `reset mientras suena vuelve a contar desde cero`() {
        val account = MusicTimeAccount()
        val t0 = 500L

        account.setPlaying(isPlaying = true, nowEpochMs = t0)
        account.reset(t0 + 5 * 60_000L)

        assertEquals(0L, account.elapsedMs(t0 + 5 * 60_000L))
        assertEquals(5 * 60_000L, account.elapsedMs(t0 + 10 * 60_000L))
    }

    @Test
    fun `los eventos fuera de orden o repetidos no corrompen la cuenta`() {
        val account = MusicTimeAccount()

        account.setPlaying(isPlaying = false, nowEpochMs = 100L)
        account.setPlaying(isPlaying = false, nowEpochMs = 200L)
        assertEquals(0L, account.elapsedMs(300L))

        account.setPlaying(isPlaying = true, nowEpochMs = 1_000L)
        // Repetir "suena" no reinicia el intervalo: la cuenta empezó en 1_000.
        account.setPlaying(isPlaying = true, nowEpochMs = 2_000L)
        assertEquals(2_000L, account.elapsedMs(3_000L))
    }
}
