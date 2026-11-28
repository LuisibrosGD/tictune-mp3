package app.tictune.timeannouncer

import app.tictune.core.fake.FakePlaybackStatusSource
import app.tictune.core.fake.FakeSettingsRepository
import app.tictune.core.model.AnnouncerSettings
import app.tictune.core.model.AppSettings
import app.tictune.core.model.TtsState
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.random.Random
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reglas 1–10 de SPEC §5.1 con reloj y TTS controlados: el temporizador solo corre mientras
 * suena música y en modo alineado el objetivo cae en los múltiplos del intervalo.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AnnouncerSchedulerTest {

    private val zone = ZoneId.of("UTC")

    /** La hora de pared avanza con el tiempo virtual del test, así espera y reloj no se separan. */
    private class TestClock(
        private val scheduler: TestCoroutineScheduler,
        var wall: Instant,
    ) : Clock() {
        var currentZone: ZoneId = ZoneId.of("UTC")

        override fun getZone(): ZoneId = currentZone

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = wall.plusMillis(scheduler.currentTime)
    }

    private class RecordingSpeaker : AnnouncerSpeaker {
        val said = mutableListOf<String>()
        var speaking = false
        private val reported = MutableStateFlow(TtsState.READY)

        override val state: StateFlow<TtsState> = reported.asStateFlow()

        fun report(state: TtsState) {
            reported.value = state
        }

        override fun isSpeaking(): Boolean = speaking

        override fun speak(text: String, volume: Float): Boolean {
            if (speaking || reported.value != TtsState.READY) return false
            said += text
            speaking = true
            return true
        }
    }

    private class Fixture(
        val clock: TestClock,
        val playing: FakePlaybackStatusSource,
        val speaker: RecordingSpeaker,
        val settings: FakeSettingsRepository,
        val scheduler: AnnouncerScheduler,
    )

    private fun fixture(
        scope: TestScope,
        settings: AnnouncerSettings,
        wall: LocalDateTime = LocalDateTime.of(2026, 11, 27, 10, 7),
        random: Random = Random(7),
    ): Fixture {
        val clock = TestClock(scope.testScheduler, wall.atZone(zone).toInstant())
        val playing = FakePlaybackStatusSource()
        val speaker = RecordingSpeaker()
        val settingsRepository = FakeSettingsRepository(AppSettings(announcer = settings))
        val scheduler = AnnouncerScheduler(
            settingsRepository = settingsRepository,
            playbackStatusSource = playing,
            speaker = speaker,
            clock = clock,
            scope = scope.backgroundScope,
            random = random,
        ).also { it.start() }
        return Fixture(clock, playing, speaker, settingsRepository, scheduler)
    }

    private fun AnnouncerScheduler.next(): LocalDateTime? = nextAnnouncementAt.value

    @Test
    fun `CA-T_2 alineado a 15 min anuncia a las 10_15 10_30 y 10_45`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true))

        f.playing.setPlaying(true)
        runCurrent()
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 15), f.scheduler.next())

        // 10:07 -> 10:15
        advanceTimeBy(8 * 60_000L)
        runCurrent()
        assertEquals(listOf(hourText(10, 15)), f.speaker.said)
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 30), f.scheduler.next())

        f.speaker.speaking = false
        advanceTimeBy(15 * 60_000L)
        runCurrent()
        assertEquals(listOf(hourText(10, 15), hourText(10, 30)), f.speaker.said)

        f.speaker.speaking = false
        advanceTimeBy(15 * 60_000L)
        runCurrent()
        assertEquals(listOf(hourText(10, 15), hourText(10, 30), hourText(10, 45)), f.speaker.said)
    }

    @Test
    fun `CA-T_5 con la musica en pausa no habla ni con el intervalo vencido`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true))

        advanceTimeBy(40 * 60_000L)
        runCurrent()

        assertTrue(f.speaker.said.isEmpty())
        assertNull(f.scheduler.next())
    }

    @Test
    fun `CA-T_6 un parpadeo de isPlaying al saltar no cambia el proximo anuncio`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true))

        f.playing.setPlaying(true)
        runCurrent()
        val before = f.scheduler.next()
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 15), before)

        // ExoPlayer pasa por BUFFERING y `isPlaying` cae a false unos ms al saltar o buscar.
        advanceTimeBy(2 * 60_000L)
        f.playing.setPlaying(false)
        advanceTimeBy(150L)
        f.playing.setPlaying(true)
        runCurrent()

        assertEquals(before, f.scheduler.next())
        assertTrue(f.speaker.said.isEmpty())

        // Y sigue anunciando a la hora de siempre.
        advanceTimeBy(6 * 60_000L)
        runCurrent()
        assertEquals(listOf(hourText(10, 15)), f.speaker.said)
    }

    @Test
    fun `CA-T_6 un parpadeo justo despues de un anuncio no repite la frase`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true))

        f.playing.setPlaying(true)
        advanceTimeBy(8 * 60_000L)
        runCurrent()
        assertEquals(1, f.speaker.said.size)

        // El salto de canción justo después cae en el mismo minuto del anuncio.
        f.speaker.speaking = false
        f.playing.setPlaying(false)
        advanceTimeBy(150L)
        f.playing.setPlaying(true)
        advanceTimeBy(400L)
        runCurrent()

        assertEquals("no debe repetir el anuncio de las 10:15", 1, f.speaker.said.size)
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 30), f.scheduler.next())
    }

    @Test
    fun `CA-T_7 apagar el interruptor cancela el proximo anuncio en menos de un segundo`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true))

        f.playing.setPlaying(true)
        runCurrent()
        assertNotNull(f.scheduler.next())

        f.settings.updateAnnouncer { it.copy(enabled = false) }
        advanceTimeBy(1_000L)
        runCurrent()

        assertNull(f.scheduler.next())
        advanceTimeBy(30 * 60_000L)
        runCurrent()
        assertTrue(f.speaker.said.isEmpty())
    }

    @Test
    fun `CA-T_12 un despertar con mas de 60 s de retraso salta ese anuncio`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true))

        f.playing.setPlaying(true)
        runCurrent()
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 15), f.scheduler.next())

        // El dispositivo estaba dormido: el reloj salta 90 s más allá del objetivo.
        advanceTimeBy(7 * 60_000L + 30_000L)
        f.clock.wall = f.clock.wall.plusSeconds(90)
        advanceTimeBy(30_000L)
        runCurrent()

        assertTrue(f.speaker.said.isEmpty())
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 30), f.scheduler.next())
    }

    @Test
    fun `reanudar justo en un multiplo salta ese y va al siguiente`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true))

        f.playing.setPlaying(true)
        runCurrent()
        // Pausa a las 10:05 y reanuda exactamente a las 10:15.
        advanceTimeBy(1 * 60_000L)
        f.playing.setPlaying(false)
        runCurrent()
        advanceTimeBy(9 * 60_000L)
        f.playing.setPlaying(true)
        runCurrent()

        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 30), f.scheduler.next())
        assertTrue(f.speaker.said.isEmpty())
    }

    @Test
    fun `CA-T_3 pausa antes del objetivo y reanuda despues no habla a las 10_30 ni a las 10_45`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true))

        f.playing.setPlaying(true)
        runCurrent()

        // Pausa a las 10:10, antes del 10:15.
        advanceTimeBy(3 * 60_000L)
        f.playing.setPlaying(false)
        runCurrent()
        assertNull(f.scheduler.next())

        // Reanuda a las 10:50: el siguiente es a las 11:00.
        advanceTimeBy(40 * 60_000L)
        f.playing.setPlaying(true)
        runCurrent()
        assertEquals(LocalDateTime.of(2026, 11, 27, 11, 0), f.scheduler.next())

        // Ni a las 10:30 ni a las 10:45 ni antes de las 11:00.
        advanceTimeBy(9 * 60_000L)
        runCurrent()
        assertTrue(f.speaker.said.isEmpty())
    }

    @Test
    fun `no alineado anuncia al completar los minutos de musica y no antes`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = false))

        f.playing.setPlaying(true)
        runCurrent()
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 22), f.scheduler.next())

        advanceTimeBy(10 * 60_000L)
        runCurrent()
        assertTrue(f.speaker.said.isEmpty())

        advanceTimeBy(5 * 60_000L)
        runCurrent()
        assertEquals(1, f.speaker.said.size)
    }

    @Test
    fun `CA-T_4 no alineado suena 20 min pausa una hora y suena 10 min habla una sola vez`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 30, alignToClock = false))

        f.playing.setPlaying(true)
        advanceTimeBy(20 * 60_000L)
        runCurrent()
        assertTrue(f.speaker.said.isEmpty())

        f.playing.setPlaying(false)
        advanceTimeBy(60 * 60_000L)
        runCurrent()
        assertTrue(f.speaker.said.isEmpty())

        f.playing.setPlaying(true)
        advanceTimeBy(10 * 60_000L)
        runCurrent()

        assertEquals(1, f.speaker.said.size)
    }

    @Test
    fun `detener el scheduler tambien reinicia la cuenta de musica`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = false))

        f.playing.setPlaying(true)
        advanceTimeBy(10 * 60_000L)
        runCurrent()

        f.scheduler.stop()
        runCurrent()
        assertNull(f.scheduler.next())

        f.scheduler.start()
        f.playing.setPlaying(true)
        runCurrent()

        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 32), f.scheduler.next())
    }

    @Test
    fun `el doble chequeo no habla si acaba de pausarse`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true))

        f.playing.setPlaying(true)
        // Suena hasta un instante antes del objetivo.
        advanceTimeBy(8 * 60_000L - 10L)
        f.playing.setPlaying(false)
        advanceTimeBy(20L)
        runCurrent()

        assertTrue(f.speaker.said.isEmpty())
    }

    @Test
    fun `sin voz en espanol no se anuncia`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true))
        f.speaker.report(TtsState.NO_SPANISH_VOICE)

        f.playing.setPlaying(true)
        advanceTimeBy(20 * 60_000L)
        runCurrent()

        assertTrue(f.speaker.said.isEmpty())
    }

    @Test
    fun `sin solapes salta el anuncio si aun se esta diciendo el anterior`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true))
        f.speaker.speaking = true

        f.playing.setPlaying(true)
        advanceTimeBy(8 * 60_000L)
        runCurrent()

        assertTrue(f.speaker.said.isEmpty())
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 30), f.scheduler.next())
    }

    @Test
    fun `la frase usa la hora del disparo truncada al minuto`() = runTest {
        val f = fixture(
            this,
            AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true),
            wall = LocalDateTime.of(2026, 11, 27, 10, 7, 1),
        )

        f.playing.setPlaying(true)
        advanceTimeBy(8 * 60_000L)
        runCurrent()

        val expected = timePhrases(LocalTime.of(10, 15))
        assertEquals(1, f.speaker.said.size)
        assertTrue(f.speaker.said.single() in expected)
    }

    @Test
    fun `cambiar el intervalo recalcula al momento`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true))

        f.playing.setPlaying(true)
        runCurrent()
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 15), f.scheduler.next())

        f.settings.updateAnnouncer { it.copy(intervalMinutes = 30) }
        advanceTimeBy(1_000L)
        runCurrent()

        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 30), f.scheduler.next())
    }

    @Test
    fun `regla 5 en no alineado cambiar el intervalo vuelve a contar el intervalo completo`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = false))

        f.playing.setPlaying(true)
        advanceTimeBy(10 * 60_000L)
        runCurrent()
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 22), f.scheduler.next())

        f.settings.updateAnnouncer { it.copy(intervalMinutes = 20) }
        runCurrent()

        // Ahora son las 10:17: los 10 minutos ya sonados no se descuentan.
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 37), f.scheduler.next())
    }

    @Test
    fun `detener el scheduler apaga el proximo anuncio`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true))

        f.playing.setPlaying(true)
        runCurrent()
        assertNotNull(f.scheduler.next())

        f.scheduler.stop()
        runCurrent()

        assertNull(f.scheduler.next())
    }

    @Test
    fun `regla 6 tras un cambio a una zona mas al oeste anuncia la hora nueva sin quedarse callado`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true))

        f.playing.setPlaying(true)
        advanceTimeBy(8 * 60_000L)
        runCurrent()
        assertEquals(1, f.speaker.said.size)

        // Justo despues de anunciar las 10:15, el telefono pasa a una zona 2 h atras: son las 08:15.
        f.speaker.speaking = false
        f.clock.currentZone = ZoneOffset.ofHours(-2)
        advanceTimeBy(30_000L)
        runCurrent()
        assertEquals(LocalDateTime.of(2026, 11, 27, 8, 30), f.scheduler.next())

        advanceTimeBy(15 * 60_000L)
        runCurrent()
        assertEquals(2, f.speaker.said.size)
        assertTrue(f.speaker.said.last() in timePhrases(LocalTime.of(8, 30)))
    }

    @Test
    fun `regla 6 un cambio de zona justo antes del objetivo no dice la hora de la zona vieja`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true))

        f.playing.setPlaying(true)
        // 10:14:45, ya en la ultima espera antes de las 10:15.
        advanceTimeBy(7 * 60_000L + 45_000L)
        f.clock.currentZone = ZoneOffset.ofHours(-2)
        advanceTimeBy(15_000L)
        runCurrent()

        assertTrue(f.speaker.said.isEmpty())
        assertEquals(LocalDateTime.of(2026, 11, 27, 8, 30), f.scheduler.next())
    }

    @Test
    fun `regla 6 en no alineado un cambio de zona justo antes del objetivo dice la hora nueva`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = false))

        f.playing.setPlaying(true)
        // 10:21:45, quedan 15 s para completar los 15 minutos de musica.
        advanceTimeBy(14 * 60_000L + 45_000L)
        f.clock.currentZone = ZoneOffset.ofHours(-2)
        advanceTimeBy(15_000L)
        runCurrent()

        assertEquals(1, f.speaker.said.size)
        assertTrue(f.speaker.said.single() in timePhrases(LocalTime.of(8, 22)))
    }

    @Test
    fun `alineado a 1 min anuncia cada minuto en punto`() = runTest {
        val f = fixture(
            this,
            AnnouncerSettings(enabled = true, intervalMinutes = 1, alignToClock = true),
            wall = LocalDateTime.of(2026, 11, 27, 10, 7, 20),
        )

        f.playing.setPlaying(true)
        runCurrent()
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 8), f.scheduler.next())

        // 10:07:20 -> 10:08:00
        advanceTimeBy(40_000L)
        runCurrent()
        for (minute in 9..11) {
            assertEquals(LocalDateTime.of(2026, 11, 27, 10, minute), f.scheduler.next())
            f.speaker.speaking = false
            advanceTimeBy(60_000L)
            runCurrent()
        }

        assertEquals(4, f.speaker.said.size)
        f.speaker.said.forEachIndexed { index, phrase ->
            assertTrue(phrase, phrase in timePhrases(LocalTime.of(10, 8 + index)))
        }
    }

    @Test
    fun `no alineado a 1 min anuncia cada minuto de musica`() = runTest {
        val f = fixture(
            this,
            AnnouncerSettings(enabled = true, intervalMinutes = 1, alignToClock = false),
            wall = LocalDateTime.of(2026, 11, 27, 10, 7, 20),
        )

        f.playing.setPlaying(true)
        runCurrent()
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 8, 20), f.scheduler.next())

        advanceTimeBy(59_999L)
        runCurrent()
        assertTrue(f.speaker.said.isEmpty())

        advanceTimeBy(1L)
        runCurrent()
        assertEquals(1, f.speaker.said.size)
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 9, 20), f.scheduler.next())

        f.speaker.speaking = false
        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(2, f.speaker.said.size)
        assertTrue(f.speaker.said.last() in timePhrases(LocalTime.of(10, 9)))
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 10, 20), f.scheduler.next())
    }

    @Test
    fun `no alineado a 1 min la pausa congela los segundos que faltan`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 1, alignToClock = false))

        f.playing.setPlaying(true)
        advanceTimeBy(40_000L)
        f.playing.setPlaying(false)
        runCurrent()
        assertNull(f.scheduler.next())

        advanceTimeBy(5 * 60_000L)
        f.playing.setPlaying(true)
        runCurrent()
        // 10:07:00 + 40 s sonando + 5 min en pausa = 10:12:40; faltan 20 s.
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 13), f.scheduler.next())
        assertTrue(f.speaker.said.isEmpty())

        advanceTimeBy(20_000L)
        runCurrent()
        assertEquals(1, f.speaker.said.size)
    }

    @Test
    fun `alineado a 1 min un anuncio que dura mas de lo que queda salta el siguiente`() = runTest {
        val f = fixture(
            this,
            AnnouncerSettings(enabled = true, intervalMinutes = 1, alignToClock = true),
            wall = LocalDateTime.of(2026, 11, 27, 10, 7, 55),
        )

        f.playing.setPlaying(true)
        advanceTimeBy(5_000L)
        runCurrent()
        assertEquals(1, f.speaker.said.size)

        // La voz sigue ocupada a las 10:09: ese anuncio se pierde, no se encola ni se solapa.
        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(1, f.speaker.said.size)
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 10), f.scheduler.next())

        // Al quedar libre no se recupera el perdido.
        f.speaker.speaking = false
        advanceTimeBy(30_000L)
        runCurrent()
        assertEquals(1, f.speaker.said.size)

        advanceTimeBy(30_000L)
        runCurrent()
        assertEquals(2, f.speaker.said.size)
        assertTrue(f.speaker.said.last() in timePhrases(LocalTime.of(10, 10)))
    }

    @Test
    fun `no alineado a 1 min un anuncio saltado por solape vuelve a contar el minuto entero`() = runTest {
        val f = fixture(this, AnnouncerSettings(enabled = true, intervalMinutes = 1, alignToClock = false))
        f.speaker.speaking = true

        f.playing.setPlaying(true)
        advanceTimeBy(60_000L)
        runCurrent()

        assertTrue(f.speaker.said.isEmpty())
        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 9), f.scheduler.next())

        f.speaker.speaking = false
        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(1, f.speaker.said.size)
    }

    private fun hourText(hour: Int, minute: Int): String =
        timePhrases(LocalTime.of(hour, minute)).first()
}
