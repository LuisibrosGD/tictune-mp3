package app.tictune.ui.common

import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {

    @Test
    fun `la duracion es minutos y segundos`() {
        assertEquals("3:42", formatDuration(222_000))
        assertEquals("0:59", formatDuration(59_999))
        assertEquals("59:59", formatDuration(3_599_000))
    }

    @Test
    fun `desde una hora la duracion lleva horas`() {
        assertEquals("1:00:00", formatDuration(3_600_000))
        assertEquals("1:02:05", formatDuration(3_725_000))
    }

    @Test
    fun `una duracion negativa se muestra como cero`() {
        assertEquals("0:00", formatDuration(-500))
    }

    @Test
    fun `las horas van en formato de 12 horas`() {
        assertEquals("3:30 p. m.", formatClockTime(LocalDateTime.of(2026, 11, 27, 15, 30)))
        assertEquals("12:05 a. m.", formatClockTime(LocalDateTime.of(2026, 11, 27, 0, 5)))
        assertEquals("12:00 p. m.", formatClockTime(LocalDateTime.of(2026, 11, 27, 12, 0)))
        assertEquals("11:59 a. m.", formatClockTime(LocalDateTime.of(2026, 11, 27, 11, 59)))
    }

    @Test
    fun `la fecha de actualizacion distingue hoy, ayer y otro dia`() {
        val clock = Clock.fixed(LocalDateTime.of(2026, 11, 27, 9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
        fun epoch(day: Int, hour: Int) =
            LocalDateTime.of(2026, 11, day, hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

        assertEquals(UpdatedDay.Today, updatedDay(epoch(27, 0), clock))
        assertEquals(UpdatedDay.Yesterday, updatedDay(epoch(26, 23), clock))
        assertEquals(UpdatedDay.On(LocalDate.of(2026, 11, 3)), updatedDay(epoch(3, 12), clock))
    }
}
