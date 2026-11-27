package app.tictune.timeannouncer

import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import app.tictune.core.model.TtsState
import app.tictune.core.model.TtsVoice
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Envuelve `TextToSpeech`: elige la voz en español (SPEC §5.2), pide el foco transitorio con
 * ducking mientras habla y lo abandona en `onDone`, `onError`, `onStop`, a los 15 s de seguridad
 * o si otra app se queda con el foco. La música nunca se pausa por un anuncio (SPEC §3.5).
 *
 * Todo el estado vive en el hilo principal. Los callbacks de `UtteranceProgressListener` llegan
 * en un hilo binder, así que el listener no toca nada: reenvía el aviso al scope de la sesión
 * (`Main.immediate`). Cada frase tiene un `utteranceId` para que un aviso viejo no corte la nueva.
 */
internal class TtsSpeaker(
    private val engineFactory: TtsEngineFactory,
    private val focusGateway: SpeechFocusGateway,
    private val scope: CoroutineScope,
    private val systemLocale: Locale = Locale.getDefault(),
    private val safetyTimeoutMs: Long = SAFETY_TIMEOUT_MS,
) : AnnouncerSpeaker {
    private val _state = MutableStateFlow(TtsState.INITIALIZING)
    override val state: StateFlow<TtsState> = _state.asStateFlow()

    private val _voices = MutableStateFlow<List<TtsVoice>>(emptyList())
    val voices: StateFlow<List<TtsVoice>> = _voices.asStateFlow()

    private var engine: TtsEngine? = null
    private var initialized = false
    private var speaking = false
    private var currentUtteranceId: String? = null
    private var safetyJob: Job? = null
    private var utteranceCounter = 0

    /** Idioma en español elegido; null hasta que el motor está listo. */
    private var spanishLocale: Locale? = null

    /** SPEC §5.4: la voz elegida; se aplica al terminar la inicialización del motor. */
    private var desiredVoiceName: String? = null

    override fun isSpeaking(): Boolean = speaking

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit

        override fun onDone(utteranceId: String?) = finishInSession(utteranceId)

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) = finishInSession(utteranceId)

        override fun onError(utteranceId: String?, errorCode: Int) = finishInSession(utteranceId)

        override fun onStop(utteranceId: String?, interrupted: Boolean) = finishInSession(utteranceId)
    }

    fun initialize() {
        if (initialized) return
        initialized = true
        createEngine()
    }

    /**
     * Sin voz con la que hablar, descarta el motor y crea otro: así se ven la voz o el motor que
     * el usuario haya instalado o cambiado desde entonces. El estado no cambia hasta que el motor
     * nuevo avisa, para que el aviso de "falta voz" no parpadee. Con voz, o mientras arranca el
     * primer motor, no hace nada.
     */
    fun recheckVoice() {
        if (_state.value != TtsState.NO_SPANISH_VOICE && _state.value != TtsState.ERROR) return
        engine?.shutdown()
        createEngine()
    }

    private fun createEngine() {
        var created: TtsEngine? = null
        // Sin motor instalado, `TextToSpeech` avisa dentro del constructor, antes de existir.
        var earlyStatus: Int? = null
        val result = engineFactory.create { status ->
            val source = created
            if (source == null) {
                earlyStatus = status
            } else {
                onEngineInitialized(source, status)
            }
        }
        created = result
        engine = result
        result.setUtteranceListener(progressListener)
        earlyStatus?.let { onEngineInitialized(result, it) }
    }

    /**
     * SPEC §5.4: `null` o una voz que ya no existe → voz por defecto del motor para el idioma
     * elegido; volver a `setLanguage` la restablece.
     */
    fun selectVoice(name: String?) {
        desiredVoiceName = name
        val engine = engine ?: return
        val locale = spanishLocale ?: return
        val voice = name?.let { wanted -> spanishVoices().firstOrNull { it.name == wanted } }
        if (voice != null) {
            engine.setVoice(voice)
        } else {
            engine.setLanguage(locale)
        }
    }

    private fun onEngineInitialized(source: TtsEngine, status: Int) {
        if (engine !== source) return
        if (status != TextToSpeech.SUCCESS) {
            _state.value = TtsState.ERROR
            return
        }
        val locale = firstSpanishAvailable(source, candidateSpanishLocales(systemLocale))
        if (locale == null) {
            _state.value = TtsState.NO_SPANISH_VOICE
            return
        }
        spanishLocale = locale
        source.setLanguage(locale)
        source.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )

        val spanish = spanishVoices()
        _voices.value = spanish.map { voice ->
            TtsVoice(
                name = voice.name,
                label = voiceLabel(voice),
                requiresNetwork = voice.isNetworkConnectionRequired,
            )
        }
        desiredVoiceName?.let(::selectVoice)
        _state.value = TtsState.READY
    }

    private fun spanishVoices(): List<Voice> =
        engine?.availableVoices().orEmpty()
            .filter { it.locale.language == "es" }
            .sortedBy { it.name }

    /** Dice [text] con el volumen de los ajustes. false si el TTS no está listo o si no hay foco. */
    override fun speak(text: String, volume: Float): Boolean {
        val engine = engine ?: return false
        if (_state.value != TtsState.READY || speaking) return false
        if (!focusGateway.requestTransientDuck(onFocusLost = ::cutPhrase)) return false

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
        }
        // Se marca ANTES de hablar: el aviso de fin puede llegar dentro de la propia llamada.
        utteranceCounter++
        val utteranceId = "tictune-$utteranceCounter"
        currentUtteranceId = utteranceId
        speaking = true

        if (engine.speak(text, params, utteranceId) != TextToSpeech.SUCCESS) {
            completePhrase()
            return false
        }
        // Si la frase ya terminó dentro de speak(), no hay nada que vigilar.
        if (speaking) {
            safetyJob = scope.launch {
                delay(safetyTimeoutMs)
                cutPhrase()
            }
        }
        return true
    }

    /** Corta la frase en curso y abandona el foco: seguro de 15 s o foco perdido. */
    private fun cutPhrase() {
        engine?.stop()
        completePhrase()
    }

    fun release() {
        completePhrase()
        engine?.shutdown()
        engine = null
        initialized = false
        desiredVoiceName = null
        spanishLocale = null
        _state.value = TtsState.INITIALIZING
        _voices.value = emptyList()
    }

    /** Se llama desde el hilo binder; ignora los avisos de una frase que ya no está en curso. */
    private fun finishInSession(utteranceId: String?) {
        scope.launch {
            if (utteranceId == currentUtteranceId) completePhrase()
        }
    }

    private fun completePhrase() {
        safetyJob?.cancel()
        safetyJob = null
        currentUtteranceId = null
        if (!speaking) return
        speaking = false
        focusGateway.abandon()
    }

    private fun voiceLabel(voice: Voice): String {
        val region = voice.locale.getDisplayCountry(Locale.forLanguageTag("es"))
        val base = if (region.isBlank()) {
            "Español"
        } else {
            "Español ($region)"
        }
        val quality = if (voice.isNetworkConnectionRequired) " · red" else ""
        return base + quality
    }

    companion object {
        const val SAFETY_TIMEOUT_MS = 15_000L
    }
}
