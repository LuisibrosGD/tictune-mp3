package app.tictune.timeannouncer

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale

/** Seam sobre `TextToSpeech` para poder usar un fake en los tests sin librerías de mocks. */
interface TtsEngine {
    fun setAudioAttributes(attributes: AudioAttributes)
    fun isLanguageAvailable(locale: Locale): Int
    fun setLanguage(locale: Locale): Int
    fun availableVoices(): Set<Voice>
    fun setVoice(voice: Voice): Int
    fun speak(text: String, params: Bundle, utteranceId: String): Int
    fun stop()
    fun shutdown()
    fun setUtteranceListener(listener: UtteranceProgressListener)
}

fun interface TtsEngineFactory {
    fun create(onInitialized: (Int) -> Unit): TtsEngine
}

internal class AndroidTtsEngine(context: Context, onInitialized: (Int) -> Unit) : TtsEngine {

    private val tts = TextToSpeech(context) { status -> onInitialized(status) }

    override fun setAudioAttributes(attributes: AudioAttributes) {
        tts.setAudioAttributes(attributes)
    }

    override fun isLanguageAvailable(locale: Locale): Int = tts.isLanguageAvailable(locale)

    override fun setLanguage(locale: Locale): Int = tts.setLanguage(locale)

    override fun availableVoices(): Set<Voice> = tts.voices.orEmpty()

    override fun setVoice(voice: Voice): Int = tts.setVoice(voice)

    override fun speak(text: String, params: Bundle, utteranceId: String): Int =
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)

    override fun stop() {
        tts.stop()
    }

    override fun shutdown() {
        tts.shutdown()
    }

    override fun setUtteranceListener(listener: UtteranceProgressListener) {
        tts.setOnUtteranceProgressListener(listener)
    }
}

/** Variantes en español a probar, en el orden de SPEC §5.2: la del sistema, es-US y es-ES. */
internal fun candidateSpanishLocales(systemLocale: Locale): List<Locale> = buildList {
    if (systemLocale.language == "es") add(systemLocale)
    add(Locale.forLanguageTag("es-US"))
    add(Locale.forLanguageTag("es-ES"))
}.distinct()

/** Una de las variantes en español que el motor acepta, o null si no hay ninguna. */
internal fun firstSpanishAvailable(engine: TtsEngine, candidates: List<Locale>): Locale? =
    candidates.firstOrNull { engine.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE }
