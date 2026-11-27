package app.tictune.ui.announcer

import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import app.cash.turbine.test
import app.tictune.core.fake.FakePlaybackStatusSource
import app.tictune.core.fake.FakeSettingsRepository
import app.tictune.core.model.AnnouncerSettings
import app.tictune.core.model.AppSettings
import app.tictune.timeannouncer.DefaultTimeAnnouncer
import app.tictune.timeannouncer.SpeechFocusGateway
import app.tictune.timeannouncer.TtsEngine
import app.tictune.timeannouncer.TtsEngineFactory
import app.tictune.ui.common.AnnouncerIndicator
import app.tictune.ui.testing.MainDispatcherRule
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * P11 contra el `DefaultTimeAnnouncer` de verdad (PLAN T5 paso 5). Solo se sustituyen el motor de
 * voz y el foco de audio, que Robolectric no ofrece.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RealTimeAnnouncerTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val settings = FakeSettingsRepository(
        AppSettings(announcer = AnnouncerSettings(enabled = true, intervalMinutes = 30)),
    )
    private val playing = FakePlaybackStatusSource()
    private val engine = FakeEngine()

    private val created = mutableListOf<DefaultTimeAnnouncer>()

    /**
     * El temporizador del anunciador no acaba solo: si un test falla sin pararlo, `runTest` se
     * queda avanzando el reloj para siempre. Por eso cada test termina con [runAnnouncerTest].
     */
    private fun runAnnouncerTest(body: suspend TestScope.() -> Unit) = runTest {
        try {
            body()
        } finally {
            created.forEach { it.stop() }
        }
    }

    private fun TestScope.announcer() = DefaultTimeAnnouncer(
        settingsRepository = settings,
        playbackStatusSource = playing,
        engineFactory = TtsEngineFactory { onInitialized -> engine.also { it.onInitialized = onInitialized } },
        focusGateway = object : SpeechFocusGateway {
            override fun requestTransientDuck(onFocusLost: () -> Unit) = true
            override fun abandon() = Unit
        },
        clock = object : Clock() {
            override fun getZone() = ZoneOffset.UTC
            override fun withZone(zone: java.time.ZoneId) = this
            override fun instant(): Instant =
                Instant.parse("2026-11-27T10:07:00Z").plusMillis(testScheduler.currentTime)
        },
        appForegroundSource = { emptyFlow() },
    ).also { created += it }

    private fun at(hour: Int, minute: Int) =
        AnnouncerIndicator.Next(LocalDateTime.of(2026, 11, 27, hour, minute))

    private fun AnnouncerSettingsViewModel.indicator() =
        (uiState.value as AnnouncerSettingsUiState.Content).indicator

    @Test
    fun `sin el servicio, P11 queda en pausa y Probar avisa de que la voz no esta lista`() = runAnnouncerTest {
        val viewModel = AnnouncerSettingsViewModel(settings, announcer())
        backgroundScope.launch { viewModel.uiState.collect {} }
        runCurrent()

        assertEquals(AnnouncerIndicator.Paused, viewModel.indicator())
        assertFalse((viewModel.uiState.value as AnnouncerSettingsUiState.Content).missingVoice)
        viewModel.testFailed.test {
            viewModel.onTest()
            awaitItem()
        }
    }

    @Test
    fun `con el servicio, Probar avisa mientras la voz arranca y despues habla sin musica`() = runAnnouncerTest {
        val announcer = announcer()
        val viewModel = AnnouncerSettingsViewModel(settings, announcer)
        backgroundScope.launch { viewModel.uiState.collect {} }
        announcer.start()
        runCurrent()

        viewModel.testFailed.test {
            viewModel.onTest()
            awaitItem()

            engine.onInitialized?.invoke(TextToSpeech.SUCCESS)
            runCurrent()
            viewModel.onTest()
            runCurrent()

            expectNoEvents()
        }
        assertEquals(1, engine.spoken)
    }

    @Test
    fun `saltar no parpadea y cambiar el intervalo actualiza la hora al momento`() = runAnnouncerTest {
        val announcer = announcer()
        val viewModel = AnnouncerSettingsViewModel(settings, announcer)
        val shown = mutableListOf<AnnouncerIndicator>()
        backgroundScope.launch {
            viewModel.uiState.collect { state ->
                (state as? AnnouncerSettingsUiState.Content)?.let { shown += it.indicator }
            }
        }
        announcer.start()
        engine.onInitialized?.invoke(TextToSpeech.SUCCESS)
        playing.setPlaying(true)
        runCurrent()
        assertEquals(at(10, 30), viewModel.indicator())

        shown.clear()
        playing.setPlaying(false)
        advanceTimeBy(150)
        playing.setPlaying(true)
        advanceTimeBy(1_000)
        assertEquals(emptyList<AnnouncerIndicator>(), shown.filter { it != at(10, 30) })

        viewModel.onIntervalChange(15)
        runCurrent()
        assertEquals(at(10, 15), viewModel.indicator())

        announcer.stop()
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(AnnouncerIndicator.Paused, viewModel.indicator())
    }

    private class FakeEngine : TtsEngine {
        var onInitialized: ((Int) -> Unit)? = null
        var spoken = 0

        override fun setAudioAttributes(attributes: AudioAttributes) = Unit
        override fun isLanguageAvailable(locale: Locale) = TextToSpeech.LANG_AVAILABLE
        override fun setLanguage(locale: Locale) = TextToSpeech.LANG_AVAILABLE
        override fun availableVoices(): Set<Voice> = emptySet()
        override fun setVoice(voice: Voice) = TextToSpeech.SUCCESS
        override fun speak(text: String, params: Bundle, utteranceId: String): Int {
            spoken++
            return TextToSpeech.SUCCESS
        }
        override fun stop() = Unit
        override fun shutdown() = Unit
        override fun setUtteranceListener(listener: UtteranceProgressListener) = Unit
    }
}
