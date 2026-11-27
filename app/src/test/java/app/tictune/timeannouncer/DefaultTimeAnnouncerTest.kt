package app.tictune.timeannouncer

import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import app.tictune.core.fake.FakePlaybackStatusSource
import app.tictune.core.fake.FakeSettingsRepository
import app.tictune.core.model.AnnouncerSettings
import app.tictune.core.model.AppSettings
import app.tictune.core.model.TtsState
import app.tictune.core.model.TtsVoice
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * El singleton del contrato tal como lo usa `PlaybackService` (CA-R.7): `start()` en `onCreate`
 * y `stop()` en `onDestroy`. `speakTest()` dice la hora aunque no suene música ni esté activado
 * (CA-11.2). El motor TTS entra por su seam porque el de Robolectric nunca avisa de la
 * inicialización; la síntesis de voz se prueba en [TtsSpeakerTest].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DefaultTimeAnnouncerTest {

    private class TestClock(
        private val scheduler: TestCoroutineScheduler,
        wall: Instant,
    ) : Clock() {
        private val start = wall
        override fun getZone(): ZoneId = ZoneId.of("UTC")
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = start.plusMillis(scheduler.currentTime)
    }

    private class FakeEngine(
        private val spanishLocales: Set<String> = setOf("es", "es_ES", "es_PE", "es_US"),
        private val voices: Set<Voice> = emptySet(),
    ) : TtsEngine {
        var onInitialized: ((Int) -> Unit)? = null
        var listener: UtteranceProgressListener? = null
        val spoken = mutableListOf<Pair<String, Bundle>>()
        var shutdownCount = 0
        var selectedVoice: Voice? = null
        var languageCalls = 0

        override fun setAudioAttributes(attributes: android.media.AudioAttributes) = Unit

        override fun isLanguageAvailable(locale: Locale): Int =
            if (locale.language in spanishLocales || "${locale.language}_${locale.country}" in spanishLocales) {
                TextToSpeech.LANG_AVAILABLE
            } else {
                TextToSpeech.LANG_NOT_SUPPORTED
            }

        override fun setLanguage(locale: Locale): Int {
            languageCalls++
            selectedVoice = null
            return isLanguageAvailable(locale)
        }

        override fun availableVoices(): Set<Voice> = voices

        override fun setVoice(voice: Voice): Int {
            selectedVoice = voice
            return TextToSpeech.SUCCESS
        }

        override fun speak(text: String, params: Bundle, utteranceId: String): Int {
            spoken += text to params
            return TextToSpeech.SUCCESS
        }

        override fun stop() = Unit

        override fun shutdown() {
            shutdownCount++
        }

        override fun setUtteranceListener(listener: UtteranceProgressListener) {
            this.listener = listener
        }
    }

    private class FakeFocus : SpeechFocusGateway {
        var abandons = 0
        override fun requestTransientDuck(onFocusLost: () -> Unit): Boolean = true
        override fun abandon() {
            abandons++
        }
    }

    private fun announcer(
        clock: Clock,
        settings: FakeSettingsRepository,
        playing: FakePlaybackStatusSource,
        engine: FakeEngine,
        focus: FakeFocus = FakeFocus(),
    ): DefaultTimeAnnouncer = DefaultTimeAnnouncer(
        settingsRepository = settings,
        playbackStatusSource = playing,
        engineFactory = TtsEngineFactory { onInitialized -> engine.also { it.onInitialized = onInitialized } },
        focusGateway = focus,
        clock = clock,
        appForegroundSource = FakeForeground(),
    )

    /** Lo que hay instalado en el teléfono: cada motor nuevo lo mira al crearse. */
    private class FakePhone(
        var hasSpanishVoice: Boolean,
        var initStatus: Int = TextToSpeech.SUCCESS,
        private val voices: Set<Voice> = emptySet(),
    ) : TtsEngineFactory {
        val engines = mutableListOf<FakeEngine>()

        /** Sin motor instalado, `TextToSpeech` avisa dentro del constructor. */
        var reportsInsideConstructor = false

        override fun create(onInitialized: (Int) -> Unit): TtsEngine {
            val engine = if (hasSpanishVoice) {
                FakeEngine(voices = voices)
            } else {
                FakeEngine(spanishLocales = emptySet())
            }
            engine.onInitialized = onInitialized
            engines += engine
            if (reportsInsideConstructor) onInitialized(initStatus)
            return engine
        }

        /** El motor más reciente avisa de que ya arrancó. */
        fun finishStarting() {
            engines.last().onInitialized?.invoke(initStatus)
        }
    }

    private class FakeForeground : AppForegroundSource {
        private val events = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
        val observers: Int get() = events.subscriptionCount.value

        override fun returnsToForeground(): Flow<Unit> = events

        fun comeToFront() {
            events.tryEmit(Unit)
        }
    }

    private fun TestScope.phoneAnnouncer(
        phone: FakePhone,
        foreground: FakeForeground,
        settings: FakeSettingsRepository = FakeSettingsRepository(),
    ): DefaultTimeAnnouncer = DefaultTimeAnnouncer(
        settingsRepository = settings,
        playbackStatusSource = FakePlaybackStatusSource(),
        engineFactory = phone,
        focusGateway = FakeFocus(),
        clock = TestClock(testScheduler, Instant.parse("2026-11-27T15:30:00Z")),
        appForegroundSource = foreground,
    )

    @Test
    fun `start inicializa el TTS y publica el estado del contrato`() = runTest {
        val clock = TestClock(testScheduler, Instant.parse("2026-11-27T10:07:00Z"))
        val settings = FakeSettingsRepository(
            AppSettings(announcer = AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true)),
        )
        val playing = FakePlaybackStatusSource()
        val engine = FakeEngine()
        val subject = announcer(clock, settings, playing, engine)

        subject.start()
        engine.onInitialized?.invoke(TextToSpeech.SUCCESS)
        advanceTimeBy(1_000L)
        runCurrent()

        assertEquals(TtsState.READY, subject.status.value.ttsState)
        assertTrue(subject.status.value.enabled)
        assertFalse(subject.status.value.isPlaying)
        assertNull(subject.status.value.nextAnnouncementAt)
    }

    @Test
    fun `con musica sonando publica el proximo anuncio alineado`() = runTest {
        val clock = TestClock(testScheduler, Instant.parse("2026-11-27T10:07:00Z"))
        val settings = FakeSettingsRepository(
            AppSettings(announcer = AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true)),
        )
        val playing = FakePlaybackStatusSource()
        val engine = FakeEngine()
        val subject = announcer(clock, settings, playing, engine)

        subject.start()
        engine.onInitialized?.invoke(TextToSpeech.SUCCESS)
        advanceTimeBy(1_000L)
        playing.setPlaying(true)
        runCurrent()

        assertEquals(LocalDateTime.of(2026, 11, 27, 10, 15), subject.status.value.nextAnnouncementAt)
        assertTrue(subject.status.value.isPlaying)
    }

    @Test
    fun `sin voz en espanol deja NO_SPANISH_VOICE y speakTest devuelve false`() = runTest {
        val clock = TestClock(testScheduler, Instant.parse("2026-11-27T10:07:00Z"))
        val engine = FakeEngine(spanishLocales = emptySet())
        val subject = announcer(clock, FakeSettingsRepository(), FakePlaybackStatusSource(), engine)

        subject.start()
        engine.onInitialized?.invoke(TextToSpeech.SUCCESS)
        advanceTimeBy(1_000L)
        runCurrent()

        assertEquals(TtsState.NO_SPANISH_VOICE, subject.status.value.ttsState)
        assertFalse(subject.speakTest())
        assertTrue(engine.spoken.isEmpty())
    }

    @Test
    fun `CA-11_2 speakTest dice la hora aunque no suene musica ni este activado`() = runTest {
        val clock = TestClock(testScheduler, Instant.parse("2026-11-27T15:30:00Z"))
        val settings = FakeSettingsRepository(
            AppSettings(announcer = AnnouncerSettings(enabled = false, voiceVolume = 0.6f)),
        )
        val engine = FakeEngine()
        val subject = announcer(clock, settings, FakePlaybackStatusSource(), engine)

        subject.start()
        engine.onInitialized?.invoke(TextToSpeech.SUCCESS)
        advanceTimeBy(1_000L)
        runCurrent()

        assertTrue(subject.speakTest())
        val (text, params) = engine.spoken.single()
        assertTrue(text in timePhrases(LocalTime.of(15, 30)))
        assertEquals(0.6f, params.getFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME), 0.001f)
        assertFalse(subject.status.value.enabled)
    }

    @Test
    fun `speakTest devuelve false sin start`() = runTest {
        val clock = TestClock(testScheduler, Instant.parse("2026-11-27T10:07:00Z"))
        val subject = announcer(clock, FakeSettingsRepository(), FakePlaybackStatusSource(), FakeEngine())

        assertFalse(subject.speakTest())
    }

    @Test
    fun `stop libera el TTS y apaga el proximo anuncio`() = runTest {
        val clock = TestClock(testScheduler, Instant.parse("2026-11-27T10:07:00Z"))
        val settings = FakeSettingsRepository(
            AppSettings(announcer = AnnouncerSettings(enabled = true, intervalMinutes = 15, alignToClock = true)),
        )
        val playing = FakePlaybackStatusSource().apply { setPlaying(true) }
        val engine = FakeEngine()
        val subject = announcer(clock, settings, playing, engine)

        subject.start()
        engine.onInitialized?.invoke(TextToSpeech.SUCCESS)
        advanceTimeBy(1_000L)
        runCurrent()

        subject.stop()
        runCurrent()

        assertEquals(1, engine.shutdownCount)
        assertNull(subject.status.value.nextAnnouncementAt)
        assertEquals(TtsState.INITIALIZING, subject.status.value.ttsState)
        assertTrue(subject.voices.value.isEmpty())
    }

    @Test
    fun `stop sin start no rompe y start se puede repetir`() = runTest {
        val clock = TestClock(testScheduler, Instant.parse("2026-11-27T10:07:00Z"))
        val engine = FakeEngine()
        val subject = announcer(clock, FakeSettingsRepository(), FakePlaybackStatusSource(), engine)

        subject.stop()
        subject.start()
        subject.start()
        engine.onInitialized?.invoke(TextToSpeech.SUCCESS)
        advanceTimeBy(1_000L)
        runCurrent()

        assertEquals(TtsState.READY, subject.status.value.ttsState)
    }

    @Test
    fun `reiniciar tras stop vuelve a crear el TTS`() = runTest {
        val clock = TestClock(testScheduler, Instant.parse("2026-11-27T10:07:00Z"))
        val engine = FakeEngine()
        val subject = announcer(clock, FakeSettingsRepository(), FakePlaybackStatusSource(), engine)

        subject.start()
        engine.onInitialized?.invoke(TextToSpeech.SUCCESS)
        advanceTimeBy(1_000L)
        subject.stop()
        runCurrent()

        subject.start()
        engine.onInitialized?.invoke(TextToSpeech.SUCCESS)
        advanceTimeBy(1_000L)
        runCurrent()

        assertEquals(TtsState.READY, subject.status.value.ttsState)
        assertEquals(1, engine.shutdownCount)
    }

    @Test
    fun `las voces del contrato salen del motor en espanol`() = runTest {
        val spanish = Voice("es-es-x-eef-local", Locale.forLanguageTag("es-ES"), 400, 300, false, emptySet())
        val english = Voice("en-us-x-sfg-local", Locale.forLanguageTag("en-US"), 400, 300, false, emptySet())
        val clock = TestClock(testScheduler, Instant.parse("2026-11-27T10:07:00Z"))
        val engine = FakeEngine(voices = setOf(spanish, english))
        val subject = announcer(clock, FakeSettingsRepository(), FakePlaybackStatusSource(), engine)

        subject.start()
        engine.onInitialized?.invoke(TextToSpeech.SUCCESS)
        advanceTimeBy(1_000L)
        runCurrent()

        assertEquals(listOf("es-es-x-eef-local"), subject.voices.value.map(TtsVoice::name))
    }

    @Test
    fun `la voz guardada se aplica al arrancar`() = runTest {
        val spanish = Voice("es-es-x-eef-local", Locale.forLanguageTag("es-ES"), 400, 300, false, emptySet())
        val clock = TestClock(testScheduler, Instant.parse("2026-11-27T10:07:00Z"))
        val settings = FakeSettingsRepository(
            AppSettings(announcer = AnnouncerSettings(voiceName = "es-es-x-eef-local")),
        )
        val engine = FakeEngine(voices = setOf(spanish))
        val subject = announcer(clock, settings, FakePlaybackStatusSource(), engine)

        subject.start()
        engine.onInitialized?.invoke(TextToSpeech.SUCCESS)
        advanceTimeBy(1_000L)
        runCurrent()

        assertEquals("es-es-x-eef-local", engine.selectedVoice?.name)
    }

    @Test
    fun `CA-11_2 elegir Voz por defecto en los ajustes quita la voz elegida`() = runTest {
        val spanish = Voice("es-es-x-eef-local", Locale.forLanguageTag("es-ES"), 400, 300, false, emptySet())
        val clock = TestClock(testScheduler, Instant.parse("2026-11-27T10:07:00Z"))
        val settings = FakeSettingsRepository(
            AppSettings(announcer = AnnouncerSettings(voiceName = "es-es-x-eef-local")),
        )
        val engine = FakeEngine(voices = setOf(spanish))
        val subject = announcer(clock, settings, FakePlaybackStatusSource(), engine)
        subject.start()
        engine.onInitialized?.invoke(TextToSpeech.SUCCESS)
        runCurrent()
        assertEquals("es-es-x-eef-local", engine.selectedVoice?.name)

        settings.updateAnnouncer { it.copy(voiceName = null) }
        runCurrent()

        assertTrue(subject.speakTest())
        assertNull(engine.selectedVoice)
    }

    @Test
    fun `cambiar otro ajuste no vuelve a fijar la voz en el motor`() = runTest {
        val clock = TestClock(testScheduler, Instant.parse("2026-11-27T10:07:00Z"))
        val settings = FakeSettingsRepository()
        val engine = FakeEngine()
        val subject = announcer(clock, settings, FakePlaybackStatusSource(), engine)
        subject.start()
        engine.onInitialized?.invoke(TextToSpeech.SUCCESS)
        runCurrent()
        val afterStart = engine.languageCalls

        settings.updateAnnouncer { it.copy(voiceVolume = 0.5f) }
        runCurrent()
        settings.updateAnnouncer { it.copy(musicDuckLevel = 0.5f) }
        runCurrent()

        assertEquals(afterStart, engine.languageCalls)
    }

    @Test
    fun `sin voz, volver al frente sin haberla instalado sigue igual`() = runTest {
        val phone = FakePhone(hasSpanishVoice = false)
        val foreground = FakeForeground()
        val subject = phoneAnnouncer(phone, foreground)
        subject.start()
        phone.finishStarting()
        val seen = mutableListOf<TtsState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            subject.status.collect { seen += it.ttsState }
        }

        foreground.comeToFront()

        // Mientras el motor nuevo arranca, P11 no debe quitar el aviso ni un instante.
        assertEquals(2, phone.engines.size)
        assertEquals(TtsState.NO_SPANISH_VOICE, subject.status.value.ttsState)

        phone.finishStarting()

        assertEquals(listOf(TtsState.NO_SPANISH_VOICE), seen.distinct())
        assertEquals(1, phone.engines.first().shutdownCount)
        assertFalse(subject.speakTest())
        assertTrue(phone.engines.all { it.spoken.isEmpty() })
        subject.stop()
    }

    @Test
    fun `sin voz, instalarla y volver al frente deja la voz lista y Probar habla`() = runTest {
        val spanish = Voice("es-es-x-eef-local", Locale.forLanguageTag("es-ES"), 400, 300, false, emptySet())
        val phone = FakePhone(hasSpanishVoice = false, voices = setOf(spanish))
        val foreground = FakeForeground()
        val settings = FakeSettingsRepository(
            AppSettings(announcer = AnnouncerSettings(voiceName = "es-es-x-eef-local", voiceVolume = 0.6f)),
        )
        val subject = phoneAnnouncer(phone, foreground, settings)
        subject.start()
        phone.finishStarting()
        assertEquals(TtsState.NO_SPANISH_VOICE, subject.status.value.ttsState)

        phone.hasSpanishVoice = true
        foreground.comeToFront()
        phone.finishStarting()

        assertEquals(TtsState.READY, subject.status.value.ttsState)
        assertEquals(listOf("es-es-x-eef-local"), subject.voices.value.map(TtsVoice::name))
        val engine = phone.engines.last()
        assertEquals("es-es-x-eef-local", engine.selectedVoice?.name)
        assertTrue(subject.speakTest())
        val (text, params) = engine.spoken.single()
        assertTrue(text in timePhrases(LocalTime.of(15, 30)))
        assertEquals(0.6f, params.getFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME), 0.001f)
        subject.stop()
    }

    @Test
    fun `con voz, volver al frente no vuelve a crear el TTS`() = runTest {
        val phone = FakePhone(hasSpanishVoice = true)
        val foreground = FakeForeground()
        val subject = phoneAnnouncer(phone, foreground)
        subject.start()
        phone.finishStarting()

        repeat(3) { foreground.comeToFront() }

        assertEquals(1, phone.engines.size)
        assertEquals(0, phone.engines.single().shutdownCount)
        assertEquals(TtsState.READY, subject.status.value.ttsState)
        subject.stop()
    }

    @Test
    fun `mientras la voz arranca, volver al frente no crea otro TTS`() = runTest {
        val phone = FakePhone(hasSpanishVoice = true)
        val foreground = FakeForeground()
        val subject = phoneAnnouncer(phone, foreground)
        subject.start()

        foreground.comeToFront()

        assertEquals(1, phone.engines.size)
        assertEquals(TtsState.INITIALIZING, subject.status.value.ttsState)
        subject.stop()
    }

    @Test
    fun `con el motor en ERROR, volver al frente lo vuelve a crear y se recupera`() = runTest {
        val phone = FakePhone(hasSpanishVoice = true, initStatus = TextToSpeech.ERROR)
        val foreground = FakeForeground()
        val subject = phoneAnnouncer(phone, foreground)
        subject.start()
        phone.finishStarting()
        assertEquals(TtsState.ERROR, subject.status.value.ttsState)

        phone.initStatus = TextToSpeech.SUCCESS
        foreground.comeToFront()
        // Un motor que falló no se recupera solo: hace falta crear otro.
        assertEquals(2, phone.engines.size)
        assertEquals(1, phone.engines.first().shutdownCount)
        phone.finishStarting()

        assertEquals(TtsState.READY, subject.status.value.ttsState)
        assertTrue(subject.speakTest())
        subject.stop()
    }

    @Test
    fun `sin motor instalado, el aviso dentro del constructor tambien vale al volver a comprobar`() = runTest {
        val phone = FakePhone(hasSpanishVoice = false, initStatus = TextToSpeech.ERROR)
            .apply { reportsInsideConstructor = true }
        val foreground = FakeForeground()
        val subject = phoneAnnouncer(phone, foreground)
        subject.start()

        foreground.comeToFront()
        assertEquals(TtsState.ERROR, subject.status.value.ttsState)

        phone.initStatus = TextToSpeech.SUCCESS
        phone.hasSpanishVoice = true
        foreground.comeToFront()

        assertEquals(3, phone.engines.size)
        assertEquals(TtsState.READY, subject.status.value.ttsState)
        subject.stop()
    }

    @Test
    fun `un motor descartado que avisa tarde no cambia el estado`() = runTest {
        val phone = FakePhone(hasSpanishVoice = false)
        val foreground = FakeForeground()
        val subject = phoneAnnouncer(phone, foreground)
        subject.start()
        phone.finishStarting()

        phone.hasSpanishVoice = true
        foreground.comeToFront()
        phone.hasSpanishVoice = false
        foreground.comeToFront()
        assertEquals(3, phone.engines.size)
        val discarded = phone.engines[1]
        discarded.onInitialized?.invoke(TextToSpeech.SUCCESS)

        assertEquals(1, discarded.shutdownCount)
        assertEquals(TtsState.NO_SPANISH_VOICE, subject.status.value.ttsState)
        subject.stop()
    }

    @Test
    fun `tras stop, volver al frente no crea ningun TTS`() = runTest {
        val phone = FakePhone(hasSpanishVoice = false)
        val foreground = FakeForeground()
        val subject = phoneAnnouncer(phone, foreground)
        subject.start()
        phone.finishStarting()
        assertEquals(1, foreground.observers)

        subject.stop()
        foreground.comeToFront()

        assertEquals(0, foreground.observers)
        assertEquals(1, phone.engines.size)
    }
}
