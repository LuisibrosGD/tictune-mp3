package app.tictune.timeannouncer

import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import app.tictune.core.model.TtsState
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
 * El `TextToSpeech` de Robolectric nunca llama a `OnInitListener`, así que el motor entra por el
 * seam [TtsEngine]. Este fake dice cuándo hay voz en español y qué acaba de hablar.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@OptIn(ExperimentalCoroutinesApi::class)
class TtsSpeakerTest {

    private class FakeTtsEngine(
        private val spanishLocales: Set<String> = setOf("es", "es_ES", "es_US", "es_PE"),
        private val voices: Set<Voice> = emptySet(),
        private val speakResult: Int = TextToSpeech.SUCCESS,
        private val initStatus: Int = TextToSpeech.SUCCESS,
    ) : TtsEngine {
        var onInitialized: ((Int) -> Unit)? = null
        var listener: UtteranceProgressListener? = null
        val spoken = mutableListOf<Pair<String, Bundle>>()
        var shutdownCount = 0
        var stopCount = 0
        var selectedLanguage: Locale? = null
        var selectedVoice: Voice? = null
        var appliedAttributes: android.media.AudioAttributes? = null

        fun completeInitialization() {
            onInitialized?.invoke(initStatus)
        }

        override fun setAudioAttributes(attributes: android.media.AudioAttributes) {
            appliedAttributes = attributes
        }

        override fun isLanguageAvailable(locale: Locale): Int =
            if (locale.language in spanishLocales || "${locale.language}_${locale.country}" in spanishLocales) {
                TextToSpeech.LANG_AVAILABLE
            } else {
                TextToSpeech.LANG_NOT_SUPPORTED
            }

        override fun setLanguage(locale: Locale): Int {
            selectedLanguage = locale
            return isLanguageAvailable(locale)
        }

        override fun availableVoices(): Set<Voice> = voices

        override fun setVoice(voice: Voice): Int {
            selectedVoice = voice
            return TextToSpeech.SUCCESS
        }

        override fun speak(text: String, params: Bundle, utteranceId: String): Int {
            if (speakResult == TextToSpeech.SUCCESS) {
                spoken += text to params
            }
            return speakResult
        }

        override fun stop() {
            stopCount++
        }

        override fun shutdown() {
            shutdownCount++
        }

        override fun setUtteranceListener(listener: UtteranceProgressListener) {
            this.listener = listener
        }
    }

    private class FakeSpeechFocus {
        var requests = 0
        var abandons = 0
        var granted = true

        fun gateway(): SpeechFocusGateway = object : SpeechFocusGateway {
            override fun requestTransientDuck(): Boolean {
                requests++
                return granted
            }

            override fun abandon() {
                abandons++
            }
        }
    }

    private fun speaker(
        engine: FakeTtsEngine,
        focus: FakeSpeechFocus = FakeSpeechFocus(),
        scope: kotlinx.coroutines.CoroutineScope,
    ): TtsSpeaker = TtsSpeaker(
        engineFactory = TtsEngineFactory { onInitialized -> engine.also { it.onInitialized = onInitialized } },
        focusGateway = focus.gateway(),
        scope = scope,
        systemLocale = Locale.forLanguageTag("es-PE"),
    )

    @Test
    fun `sin voz en español queda en NO_SPANISH_VOICE y no habla`() = runTest {
        val engine = FakeTtsEngine(spanishLocales = emptySet())
        val subject = speaker(engine, scope = backgroundScope).apply { initialize() }
        engine.completeInitialization()

        assertEquals(TtsState.NO_SPANISH_VOICE, subject.state.value)
        assertFalse(subject.speak("Hola", volume = 1.0f))
        assertTrue(engine.spoken.isEmpty())
    }

    @Test
    fun `con voz en español queda READY y habla con el volumen de los ajustes`() = runTest {
        val engine = FakeTtsEngine()
        val subject = speaker(engine, scope = backgroundScope).apply { initialize() }
        engine.completeInitialization()

        assertEquals(TtsState.READY, subject.state.value)
        assertEquals("es_PE", engine.selectedLanguage.toString())
        assertEquals(
            android.media.AudioAttributes.CONTENT_TYPE_SPEECH,
            engine.appliedAttributes?.contentType,
        )
        assertEquals(
            android.media.AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE,
            engine.appliedAttributes?.usage,
        )

        assertTrue(subject.speak("Son las tres", volume = 0.4f))

        assertEquals("Son las tres", engine.spoken.single().first)
        assertEquals(0.4f, engine.spoken.single().second.getFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME), 0.001f)
    }

    @Test
    fun `prefiere la variante del sistema y cae a es-US y es-ES`() = runTest {
        val localEngine = FakeTtsEngine(spanishLocales = setOf("es_US"))
        val local = speaker(localEngine, scope = backgroundScope).apply { initialize() }
        localEngine.completeInitialization()
        assertEquals(TtsState.READY, local.state.value)
        assertEquals("es_US", localEngine.selectedLanguage.toString())

        val esEngine = FakeTtsEngine(spanishLocales = setOf("es_ES"))
        val es = speaker(esEngine, scope = backgroundScope).apply { initialize() }
        esEngine.completeInitialization()
        assertEquals(TtsState.READY, es.state.value)
        assertEquals("es_ES", esEngine.selectedLanguage.toString())
    }

    @Test
    fun `usa la voz elegida si existe y la de por defecto si ya no esta`() = runTest {
        val voice = Voice("es-es-x-eef-local", Locale.forLanguageTag("es-ES"), 400, 300, false, emptySet())
        val engine = FakeTtsEngine(voices = setOf(voice))
        val subject = speaker(engine, scope = backgroundScope).apply { initialize() }
        engine.completeInitialization()

        subject.selectVoice("es-es-x-eef-local")
        assertEquals("es-es-x-eef-local", engine.selectedVoice?.name)
        assertEquals(listOf("es-es-x-eef-local"), subject.voices.value.map { it.name })

        val other = FakeTtsEngine(voices = emptySet())
        val fallback = speaker(other, scope = backgroundScope).apply { initialize() }
        other.completeInitialization()
        fallback.selectVoice("voz-que-ya-no-existe")
        assertEquals(TtsState.READY, fallback.state.value)
        assertNull(other.selectedVoice)
    }

    @Test
    fun `publica solo las voces en español con su etiqueta`() = runTest {
        val spanish = Voice("es-es-x-eef-local", Locale.forLanguageTag("es-ES"), 400, 300, false, emptySet())
        val english = Voice("en-us-x-sfg-local", Locale.forLanguageTag("en-US"), 400, 300, false, emptySet())
        val engine = FakeTtsEngine(voices = setOf(spanish, english))
        val subject = speaker(engine, scope = backgroundScope).apply { initialize() }
        engine.completeInitialization()

        assertEquals(listOf("es-es-x-eef-local"), subject.voices.value.map { it.name })
        assertFalse(subject.voices.value.single().requiresNetwork)
        assertTrue(subject.voices.value.single().label.isNotBlank())
    }

    @Test
    fun `pide foco transitorio con ducking y lo abandona al terminar`() = runTest {
        val engine = FakeTtsEngine()
        val focus = FakeSpeechFocus()
        val subject = speaker(engine, focus, scope = backgroundScope).apply { initialize() }
        engine.completeInitialization()

        assertTrue(subject.speak("Son las tres", volume = 1.0f))
        assertEquals(1, focus.requests)
        assertTrue(subject.isSpeaking())

        engine.listener?.onDone("utt")

        assertEquals(1, focus.abandons)
        assertFalse(subject.isSpeaking())
    }

    @Test
    fun `abandona el foco en onStop onError y al liberar`() = runTest {
        val engine = FakeTtsEngine()
        val focus = FakeSpeechFocus()
        val subject = speaker(engine, focus, scope = backgroundScope).apply { initialize() }
        engine.completeInitialization()

        assertTrue(subject.speak("Una", volume = 1.0f))
        engine.listener?.onStop("a", true)
        assertEquals(1, focus.abandons)

        assertTrue(subject.speak("Dos", volume = 1.0f))
        engine.listener?.onError("b")
        assertEquals(2, focus.abandons)

        assertTrue(subject.speak("Tres", volume = 1.0f))
        subject.release()
        assertEquals(3, focus.abandons)
        assertEquals(1, engine.shutdownCount)
    }

    @Test
    fun `sin foco o con el motor fallando no queda hablando`() = runTest {
        val noFocus = FakeSpeechFocus().apply { granted = false }
        val engine = FakeTtsEngine()
        val subject = speaker(engine, noFocus, scope = backgroundScope).apply { initialize() }
        engine.completeInitialization()
        assertFalse(subject.speak("Nada", volume = 1.0f))
        assertFalse(subject.isSpeaking())
        assertTrue(engine.spoken.isEmpty())

        val failing = FakeTtsEngine(speakResult = TextToSpeech.ERROR)
        val other = speaker(failing, scope = backgroundScope).apply { initialize() }
        failing.completeInitialization()
        assertFalse(other.speak("Nada", volume = 1.0f))
        assertFalse(other.isSpeaking())
    }

    @Test
    fun `el seguro de 15 s abandona el foco si el motor no avisa`() = runTest {
        val engine = FakeTtsEngine()
        val focus = FakeSpeechFocus()
        val subject = speaker(engine, focus, scope = backgroundScope).apply { initialize() }
        engine.completeInitialization()

        assertTrue(subject.speak("Son las tres", volume = 1.0f))
        assertEquals(0, focus.abandons)

        testScheduler.advanceTimeBy(15_001L)

        assertEquals(1, focus.abandons)
        assertFalse(subject.isSpeaking())
    }

    @Test
    fun `initialize es idempotente y release permite volver a inicializar`() = runTest {
        val engine = FakeTtsEngine()
        val subject = speaker(engine, scope = backgroundScope)
        subject.initialize()
        subject.initialize()
        engine.completeInitialization()
        assertEquals(TtsState.READY, subject.state.value)

        subject.release()
        assertEquals(1, engine.shutdownCount)

        val again = FakeTtsEngine()
        val second = speaker(again, scope = backgroundScope)
        second.initialize()
        again.completeInitialization()
        assertEquals(TtsState.READY, second.state.value)
    }
}
