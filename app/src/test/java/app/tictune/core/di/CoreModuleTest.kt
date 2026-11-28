package app.tictune.core.di

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** El reloj inyectado sigue la zona del teléfono con el proceso vivo (SPEC §5.1 regla 6). */
class CoreModuleTest {

    private val originalZone = TimeZone.getDefault()

    @After
    fun restoreZone() {
        TimeZone.setDefault(originalZone)
    }

    @Test
    fun `el reloj sigue un cambio de zona horaria con el proceso vivo`() {
        val lima = ZoneId.of("America/Lima")
        val madrid = ZoneId.of("Europe/Madrid")
        TimeZone.setDefault(TimeZone.getTimeZone(lima))
        val clock = CoreModule.provideClock()
        assertEquals(lima, clock.zone)

        TimeZone.setDefault(TimeZone.getTimeZone(madrid))

        assertEquals(madrid, clock.zone)
        val before = LocalDateTime.now(madrid)
        val now = LocalDateTime.now(clock)
        val after = LocalDateTime.now(madrid)
        assertTrue("$now fuera de $before..$after", now in before..after)
    }

    @Test
    fun `el reloj da el instante actual y withZone fija la zona pedida`() {
        val clock = CoreModule.provideClock()

        val before = Instant.now()
        val instant = clock.instant()
        val after = Instant.now()
        assertTrue("$instant fuera de $before..$after", instant in before..after)

        val fixed = clock.withZone(ZoneOffset.ofHours(3))
        TimeZone.setDefault(TimeZone.getTimeZone("America/Lima"))
        assertEquals(ZoneOffset.ofHours(3), fixed.zone)
    }
}
