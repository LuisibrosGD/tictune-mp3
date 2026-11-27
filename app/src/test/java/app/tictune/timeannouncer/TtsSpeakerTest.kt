package app.tictune.timeannouncer

import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import app.tictune.core.model.TtsState
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
        /** Si se rellena, `speak()` avisa del final dentro de la propia llamada. */
        private val completeSynchronously: ((UtteranceProgressListener, String) -> Unit)? = null,
    ) : TtsEngine {
        var onInitialized: ((Int) -> Unit)? = null
        var listener: UtteranceProgressListener? = null
        val spoken = mutableListOf<Pair<String, Bundle>>()
        val languageCalls = mutableListOf<Locale>()
        val voiceCalls = mutableListOf<Voice>()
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
            languageCalls += locale
            selectedVoice = null
            return isLanguageAvailable(locale)
        }

        override fun availableVoices(): Set<Voice> = voices

        override fun setVoice(voice: Voice): Int {
            selectedVoice = voice
            voiceCalls += voice
            return TextToSpeech.SUCCESS
        }

        override fun speak(text: String, params: Bundle, utteranceId: String): Int {
            if (speakResult == TextToSpeech.SUCCESS) spoken += text to params
            listener?.let { completeSynchronously?.invoke(it, utteranceId) }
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
        var onFocusLost: (() -> Unit)? = null

        fun gateway(): SpeechFocusGateway = object : SpeechFocusGateway {
            override fun requestTransientDuck(onFocusLost: () -> Unit): Boolean {
                requests++
                this@FakeSpeechFocus.onFocusLost = onFocusLost
                return granted
            }

            override fun abandon() {
                abandons++
            }
        }

        fun loseFocus() {
            onFocusLost?.invoke()
        }
    }

    private fun speaker(
        engine: FakeTtsEngine,
        focus: FakeSpeechFocus = FakeSpeechFocus(),
        factoryStatus: Int? = null,
        scope: CoroutineScope,
    ): TtsSpeaker = TtsSpeaker(
        engineFactory = TtsEngineFactory { onInitialized ->
            factoryStatus?.let { onInitialized(it) }
            engine.also { it.onInitialized = onInitialized }
        },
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
    fun `usa la voz elegida si existe`() = runTest {
        val voice = Voice("es-es-x-eef-local", Locale.forLanguageTag("es-ES"), 400, 300, false, emptySet())
        val engine = FakeTtsEngine(voices = setOf(voice))
        val subject = speaker(engine, scope = backgroundScope).apply { initialize() }
        engine.completeInitialization()

        subject.selectVoice("es-es-x-eef-local")

        assertEquals("es-es-x-eef-local", engine.selectedVoice?.name)
        assertEquals(listOf("es-es-x-eef-local"), subject.voices.value.map { it.name })
    }

    @Test
    fun `voz por defecto vuelve a la voz del idioma tras elegir otra`() = runTest {
        val chosen = Voice("es-es-x-eef-local", Locale.forLanguageTag("es-ES"), 400, 300, false, emptySet())
        val engine = FakeTtsEngine(voices = setOf(chosen))
        val subject = speaker(engine, scope = backgroundScope).apply { initialize() }
        engine.completeInitialization()

        subject.selectVoice("es-es-x-eef-local")
        assertEquals("es-es-x-eef-local", engine.selectedVoice?.name)
        val languageCallsAfterInit = engine.languageCalls.size

        // SPEC 5.4: la opción "Voz por defecto" de P11 manda null.
        subject.selectVoice(null)

        assertNull(engine.selectedVoice)
        assertEquals(
            "volver a setLanguage restablece la voz por defecto",
            languageCallsAfterInit + 1,
            engine.languageCalls.size,
        )
        assertEquals("es_PE", engine.selectedLanguage.toString())
    }

    @Test
    fun `voz que ya no existe vuelve a la voz del idioma tras elegir otra`() = runTest {
        val chosen = Voice("es-es-x-eef-local", Locale.forLanguageTag("es-ES"), 400, 300, false, emptySet())
        val engine = FakeTtsEngine(voices = setOf(chosen))
        val subject = speaker(engine, scope = backgroundScope).apply { initialize() }
        engine.completeInitialization()

        subject.selectVoice("es-es-x-eef-local")
        val languageCallsAfterInit = engine.languageCalls.size

        subject.selectVoice("voz-que-ya-no-existe")

        assertNull(engine.selectedVoice)
        assertEquals(languageCallsAfterInit + 1, engine.languageCalls.size)
    }

    @Test
    fun `si la voz guardada ya no existe al arrancar queda la de por defecto`() = runTest {
        val engine = FakeTtsEngine()
        val subject = speaker(engine, scope = backgroundScope).apply { initialize() }
        subject.selectVoice("voz-que-ya-no-existe")
        engine.completeInitialization()

        assertEquals(TtsState.READY, subject.state.value)
        assertNull(engine.selectedVoice)
        assertEquals("es_PE", engine.selectedLanguage.toString())
    }

    @Test
    fun `la voz guardada se aplica al inicializar`() = runTest {
        val voice = Voice("es-es-x-eef-local", Locale.forLanguageTag("es-ES"), 400, 300, false, emptySet())
        val engine = FakeTtsEngine(voices = setOf(voice))
        val subject = speaker(engine, scope = backgroundScope).apply { initialize() }
        subject.selectVoice("es-es-x-eef-local")
        engine.completeInitialization()

        assertEquals("es-es-x-eef-local", engine.selectedVoice?.name)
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

        engine.listener?.onDone("tictune-1")
        testScheduler.runCurrent()

        assertEquals(1, focus.abandons)
        assertFalse(subject.isSpeaking())
    }

    @Test
    fun `un callback del hilo del TTS no toca el estado hasta llegar a la sesion`() = runTest {
        val engine = FakeTtsEngine()
        val focus = FakeSpeechFocus()
        val subject = speaker(engine, focus, scope = backgroundScope).apply { initialize() }
        engine.completeInitialization()
        assertTrue(subject.speak("Son las tres", volume = 1.0f))

        engine.listener?.onDone("tictune-1")

        // El hilo binder solo encola: el estado lo cambia la sesión (hilo principal).
        assertTrue(subject.isSpeaking())
        assertEquals(0, focus.abandons)

        testScheduler.runCurrent()

        assertFalse(subject.isSpeaking())
        assertEquals(1, focus.abandons)
    }

    @Test
    fun `con despacho inmediato un error dentro de speak abandona el foco una sola vez`() = runTest {
        // Como Main.immediate: el aviso se procesa dentro de la propia llamada a speak.
        val engine = FakeTtsEngine(
            speakResult = TextToSpeech.ERROR,
            completeSynchronously = { listener, id -> listener.onError(id, TextToSpeech.ERROR) },
        )
        val focus = FakeSpeechFocus()
        val immediate = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val subject = speaker(engine, focus, scope = immediate).apply { initialize() }
        engine.completeInitialization()

        assertFalse(subject.speak("Son las tres", volume = 1.0f))

        assertFalse(subject.isSpeaking())
        assertEquals(1, focus.abandons)
    }

    @Test
    fun `un onError dentro de speak no deja la frase abierta ni el foco tomado`() = runTest {
        val engine = FakeTtsEngine(
            completeSynchronously = { listener, id -> listener.onError(id, TextToSpeech.ERROR) },
        )
        val focus = FakeSpeechFocus()
        val subject = speaker(engine, focus, scope = backgroundScope).apply { initialize() }
        engine.completeInitialization()

        assertTrue(subject.speak("Son las tres", volume = 1.0f))
        testScheduler.runCurrent()

        // B1: el aviso llega antes de que se marcase speaking=true en el código anterior.
        assertFalse(subject.isSpeaking())
        assertEquals(1, focus.abandons)

        // Y el seguro de 15 s no vuelve a abandonar el foco por una frase ya cerrada.
        testScheduler.advanceTimeBy(16_000L)
        assertEquals(1, focus.abandons)
    }

    @Test
    fun `con despacho inmediato un onDone dentro de speak tampoco deja la frase abierta`() = runTest {
        val engine = FakeTtsEngine(
            completeSynchronously = { listener, id -> listener.onDone(id) },
        )
        val focus = FakeSpeechFocus()
        val immediate = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val subject = speaker(engine, focus, scope = immediate).apply { initialize() }
        engine.completeInitialization()

        assertTrue(subject.speak("Son las tres", volume = 1.0f))

        assertFalse(subject.isSpeaking())
        assertEquals(1, focus.abandons)

        // Sin seguro de 15 s pendiente por una frase ya cerrada.
        testScheduler.advanceTimeBy(16_000L)
        testScheduler.runCurrent()
        assertEquals(0, engine.stopCount)
    }

    @Test
    fun `un callback de una frase vieja no corta la nueva`() = runTest {
        val engine = FakeTtsEngine()
        val focus = FakeSpeechFocus()
        val subject = speaker(engine, focus, scope = backgroundScope).apply { initialize() }
        engine.completeInitialization()

        assertTrue(subject.speak("Primera", volume = 1.0f))
        engine.listener?.onDone("tictune-1")
        testScheduler.runCurrent()
        assertEquals(1, focus.abandons)

        assertTrue(subject.speak("Segunda", volume = 1.0f))
        engine.listener?.onDone("tictune-1")
        testScheduler.runCurrent()

        assertTrue("un callback tardío de la primera no debe cortar la segunda", subject.isSpeaking())
        assertEquals(1, focus.abandons)
    }

    @Test
    fun `abandona el foco en onStop onError y al liberar`() = runTest {
        val engine = FakeTtsEngine()
        val focus = FakeSpeechFocus()
        val subject = speaker(engine, focus, scope = backgroundScope).apply { initialize() }
        engine.completeInitialization()

        assertTrue(subject.speak("Una", volume = 1.0f))
        engine.listener?.onStop("tictune-1", true)
        testScheduler.runCurrent()
        assertEquals(1, focus.abandons)

        assertTrue(subject.speak("Dos", volume = 1.0f))
        engine.listener?.onError("tictune-2")
        testScheduler.runCurrent()
        assertEquals(2, focus.abandons)

        assertTrue(subject.speak("Tres", volume = 1.0f))
        subject.release()
        assertEquals(3, focus.abandons)
        assertEquals(1, engine.shutdownCount)
    }

    @Test
    fun `si otra app se queda con el foco la frase se corta y se abandona`() = runTest {
        val engine = FakeTtsEngine()
        val focus = FakeSpeechFocus()
        val subject = speaker(engine, focus, scope = backgroundScope).apply { initialize() }
        engine.completeInitialization()

        assertTrue(subject.speak("Son las tres", volume = 1.0f))
        assertEquals(0, engine.stopCount)

        // Una llamada entrante: el gateway avisa de LOSS_TRANSIENT.
        focus.loseFocus()

        assertEquals(1, engine.stopCount)
        assertFalse(subject.isSpeaking())
        assertEquals(1, focus.abandons)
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
    fun `un error de inicializacion sincrono no deja INITIALIZING`() = runTest {
        val engine = FakeTtsEngine()
        // Sin motor TTS instalado, TextToSpeech avisa dentro del constructor.
        val subject = speaker(engine, factoryStatus = TextToSpeech.ERROR, scope = backgroundScope)
            .apply { initialize() }

        assertEquals(TtsState.ERROR, subject.state.value)
        assertFalse(subject.speak("Hola", volume = 1.0f))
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
        assertEquals(1, engine.stopCount)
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
