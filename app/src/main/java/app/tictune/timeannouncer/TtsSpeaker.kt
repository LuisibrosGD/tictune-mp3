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
 * ducking mientras habla y lo abandona en `onDone`, `onError`, `onStop` o a los 15 s de seguridad.
 * La música nunca se pausa por un anuncio (SPEC §3.5).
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
    private var safetyJob: Job? = null
    private var utteranceCounter = 0

    /** SPEC §5.4: la voz elegida; se aplica al terminar la inicialización del motor. */
    private var desiredVoiceName: String? = null

    private var speaking = false

    override fun isSpeaking(): Boolean = speaking

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit

        override fun onDone(utteranceId: String?) = finishSpeaking()

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) = finishSpeaking()

        override fun onError(utteranceId: String?, errorCode: Int) = finishSpeaking()

        override fun onStop(utteranceId: String?, interrupted: Boolean) = finishSpeaking()
    }

    fun initialize() {
        if (initialized) return
        initialized = true
        var created: TtsEngine? = null
        created = engineFactory.create { status -> onEngineInitialized(created, status) }
        engine = created
        created?.setUtteranceListener(progressListener)
    }

    /** SPEC §5.4: si la voz guardada ya no existe, se usa la de por defecto. */
    fun selectVoice(name: String?) {
        desiredVoiceName = name
        val engine = engine ?: return
        name?.let { wanted -> spanishVoices().firstOrNull { it.name == wanted } }?.let(engine::setVoice)
    }

    private fun onEngineInitialized(source: TtsEngine?, status: Int) {
        if (source == null || engine !== source) return
        if (status != TextToSpeech.SUCCESS) {
            _state.value = TtsState.ERROR
            return
        }
        val locale = firstSpanishAvailable(source, candidateSpanishLocales(systemLocale))
        if (locale == null) {
            _state.value = TtsState.NO_SPANISH_VOICE
            return
        }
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
        desiredVoiceName?.let { wanted ->
            spanish.firstOrNull { it.name == wanted }?.let(source::setVoice)
        }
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
        if (!focusGateway.requestTransientDuck()) return false

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
        }
        utteranceCounter++
        if (engine.speak(text, params, "tictune-$utteranceCounter") != TextToSpeech.SUCCESS) {
            focusGateway.abandon()
            return false
        }
        speaking = true
        safetyJob?.cancel()
        safetyJob = scope.launch {
            delay(safetyTimeoutMs)
            if (speaking) {
                engine.stop()
                finishSpeaking()
            }
        }
        return true
    }

    fun stop() {
        engine?.stop()
        finishSpeaking()
    }

    fun release() {
        safetyJob?.cancel()
        safetyJob = null
        finishSpeaking()
        engine?.shutdown()
        engine = null
        initialized = false
        desiredVoiceName = null
        _state.value = TtsState.INITIALIZING
        _voices.value = emptyList()
    }

    private fun finishSpeaking() {
        safetyJob?.cancel()
        safetyJob = null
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
