package app.tictune.timeannouncer

import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import app.tictune.core.fake.FakeSettingsRepository
import app.tictune.core.model.AnnouncerSettings
import app.tictune.core.model.AppSettings
import app.tictune.player.AudioFocusController
import app.tictune.player.AudioFocusGateway
import app.tictune.player.AudioFocusTarget
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * CA-T.8 y SPEC §3.5: la frase pide `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`, así que el
 * [AudioFocusController] real de T2 recibe `LOSS_TRANSIENT_CAN_DUCK`, baja la música a
 * `musicDuckLevel` **sin pausarla** y la sube al abandonar el foco. Ninguno de los dos toca el
 * volumen del sistema: la atenuación va en la línea de ganancia del player.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TimeAnnouncerFocusIntegrationTest {

    /** Sistema de foco compartido: reparte los cambios como lo haría el AudioManager real. */
    private class SharedFocusSystem : AudioFocusGateway, SpeechFocusGateway {
        private var playerListener: ((Int) -> Unit)? = null
        var lastSpeechRequest: Int? = null
        var abandons = 0
        private var speechOnFocusLost: (() -> Unit)? = null
        private var callInProgress = false

        /** La llamada pide el foco por encima de todos: lo pierden la frase y el player. */
        fun incomingCall() {
            callInProgress = true
            playerListener?.invoke(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
            speechOnFocusLost?.invoke()
        }

        fun callEnds() {
            callInProgress = false
            playerListener?.invoke(AudioManager.AUDIOFOCUS_GAIN)
        }

        override fun requestFocus(listener: (Int) -> Unit): Int {
            playerListener = listener
            return AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }

        override fun abandonFocus() = Unit

        override fun requestTransientDuck(onFocusLost: () -> Unit): Boolean {
            lastSpeechRequest = AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            speechOnFocusLost = onFocusLost
            // Lo que hace el sistema con el dueño del foco: avisar de la atenuación.
            playerListener?.invoke(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
            return true
        }

        override fun abandon() {
            abandons++
            speechOnFocusLost = null
            // Al abandonar la frase, el player recupera GAIN salvo que la llamada siga con el foco.
            if (!callInProgress) playerListener?.invoke(AudioManager.AUDIOFOCUS_GAIN)
        }
    }

    private class FakePlayerTarget : AudioFocusTarget {
        var playing = false
        var pauseCalls = 0
        var currentGain = 1.0f

        override fun isActivelyPlaying(): Boolean = playing
        override fun pauseFromFocus() {
            pauseCalls++
            playing = false
        }

        override fun resumeFromFocus() {
            playing = true
        }

        override fun setDuckGain(gain: Float) {
            currentGain = gain
        }
    }

    private class SpanishEngine : TtsEngine {
        var onInitialized: ((Int) -> Unit)? = null
        var listener: UtteranceProgressListener? = null
        val spoken = mutableListOf<String>()
        var stopCount = 0

        override fun setAudioAttributes(attributes: android.media.AudioAttributes) = Unit

        override fun isLanguageAvailable(locale: Locale): Int = TextToSpeech.LANG_AVAILABLE

        override fun setLanguage(locale: Locale): Int = TextToSpeech.LANG_AVAILABLE

        override fun availableVoices(): Set<Voice> = emptySet()

        override fun setVoice(voice: Voice): Int = TextToSpeech.SUCCESS

        override fun speak(text: String, params: Bundle, utteranceId: String): Int {
            spoken += text
            return TextToSpeech.SUCCESS
        }

        override fun stop() {
            stopCount++
        }

        override fun shutdown() = Unit

        override fun setUtteranceListener(listener: UtteranceProgressListener) {
            this.listener = listener
        }
    }

    @Test
    fun `CA-T_8 mientras habla la musica baja a musicDuckLevel sin pausarse y vuelve al terminar`() = runTest {
        val focus = SharedFocusSystem()
        val player = FakePlayerTarget().apply { playing = true }
        val settings = FakeSettingsRepository(
            AppSettings(announcer = AnnouncerSettings(musicDuckLevel = 0.25f)),
        )
        val playerFocus = AudioFocusController(
            audioFocusGateway = focus,
            settingsRepository = settings,
            scope = backgroundScope,
            rampDurationMs = 200L,
        ).apply { attachTarget(player) }
        assertTrue(playerFocus.requestFocus())

        val engine = SpanishEngine()
        val speaker = TtsSpeaker(
            engineFactory = TtsEngineFactory { onInitialized -> engine.also { it.onInitialized = onInitialized } },
            focusGateway = focus,
            scope = backgroundScope,
            systemLocale = Locale.forLanguageTag("es-PE"),
        ).apply { initialize() }
        engine.onInitialized?.invoke(TextToSpeech.SUCCESS)

        // La frase pide el foco transitorio: la música baja, nunca se pausa.
        assertTrue(speaker.speak("Son las tres", volume = 1.0f))
        advanceTimeBy(300L)
        runCurrent()

        assertEquals(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK, focus.lastSpeechRequest)
        assertEquals(0, player.pauseCalls)
        assertTrue(player.playing)
        assertEquals(0.25f, player.currentGain, 0.001f)

        // Al terminar la frase se abandona el foco: la música vuelve a su nivel, sin reanudar nada.
        engine.listener?.onDone("tictune-1")
        advanceTimeBy(300L)
        runCurrent()

        assertEquals(0, player.pauseCalls)
        assertTrue(player.playing)
        assertEquals(1.0f, player.currentGain, 0.001f)
        assertEquals(1, focus.abandons)
    }

    @Test
    fun `un anuncio no pausa la musica aunque el player ya sonaba`() = runTest {
        val focus = SharedFocusSystem()
        val player = FakePlayerTarget().apply { playing = true }
        val playerFocus = AudioFocusController(
            audioFocusGateway = focus,
            settingsRepository = FakeSettingsRepository(),
            scope = backgroundScope,
            rampDurationMs = 0L,
        ).apply { attachTarget(player) }
        playerFocus.requestFocus()

        val engine = SpanishEngine()
        val speaker = TtsSpeaker(
            engineFactory = TtsEngineFactory { onInitialized -> engine.also { it.onInitialized = onInitialized } },
            focusGateway = focus,
            scope = backgroundScope,
            systemLocale = Locale.forLanguageTag("es-PE"),
        ).apply { initialize() }
        engine.onInitialized?.invoke(TextToSpeech.SUCCESS)

        repeat(3) { round ->
            assertTrue(speaker.speak("Frase $round", volume = 1.0f))
            advanceTimeBy(5_000L)
            engine.listener?.onDone("tictune-${round + 1}")
            advanceTimeBy(5_000L)
            runCurrent()
        }

        assertEquals(0, player.pauseCalls)
        assertTrue(player.playing)
        assertFalse(speaker.isSpeaking())
    }

    @Test
    fun `CA-T_10 si entra una llamada mientras habla la frase se corta y la musica espera a que cuelgue`() = runTest {
        val focus = SharedFocusSystem()
        val player = FakePlayerTarget().apply { playing = true }
        val playerFocus = AudioFocusController(
            audioFocusGateway = focus,
            settingsRepository = FakeSettingsRepository(),
            scope = backgroundScope,
            rampDurationMs = 0L,
        ).apply { attachTarget(player) }
        playerFocus.requestFocus()

        val engine = SpanishEngine()
        val speaker = TtsSpeaker(
            engineFactory = TtsEngineFactory { onInitialized -> engine.also { it.onInitialized = onInitialized } },
            focusGateway = focus,
            scope = backgroundScope,
            systemLocale = Locale.forLanguageTag("es-PE"),
        ).apply { initialize() }
        engine.onInitialized?.invoke(TextToSpeech.SUCCESS)
        assertTrue(speaker.speak("Son las tres", volume = 1.0f))

        focus.incomingCall()

        assertFalse(speaker.isSpeaking())
        assertEquals(1, engine.stopCount)
        assertEquals(1, focus.abandons)
        assertFalse("la música sigue en pausa durante la llamada", player.playing)

        focus.callEnds()

        assertTrue(player.playing)
        assertEquals(1.0f, player.currentGain, 0.001f)
    }
}
