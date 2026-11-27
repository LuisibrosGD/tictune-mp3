package app.tictune.timeannouncer

import app.tictune.core.contract.PlaybackStatusSource
import app.tictune.core.contract.SettingsRepository
import app.tictune.core.contract.TimeAnnouncer
import app.tictune.core.model.AnnouncerStatus
import app.tictune.core.model.TtsState
import app.tictune.core.model.TtsVoice
import java.time.Clock
import java.time.LocalDateTime
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Implementación real del contrato. `PlaybackService` (T2) llama `start()` en `onCreate` y
 * `stop()` en `onDestroy` (CA-R.7). Todo el trabajo vive en el scope del servicio: `stop()` lo
 * cancela y libera el TTS; `start()` vuelve a crear ambos. Mientras no haya voz, cada vuelta de
 * la app al frente la comprueba otra vez ([TtsSpeaker.recheckVoice]).
 */
@Singleton
class DefaultTimeAnnouncer @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val playbackStatusSource: PlaybackStatusSource,
    private val engineFactory: TtsEngineFactory,
    private val focusGateway: SpeechFocusGateway,
    private val clock: Clock,
    private val appForegroundSource: AppForegroundSource,
) : TimeAnnouncer {

    private val _status = MutableStateFlow(AnnouncerStatus())
    override val status: StateFlow<AnnouncerStatus> = _status.asStateFlow()

    private val _voices = MutableStateFlow<List<TtsVoice>>(emptyList())
    override val voices: StateFlow<List<TtsVoice>> = _voices.asStateFlow()

    @Volatile
    private var session: Session? = null

    private class Session(
        val scope: CoroutineScope,
        val speaker: TtsSpeaker,
        val scheduler: AnnouncerScheduler,
    )

    private fun createSession(): Session {
        // El TTS exige el hilo principal para construirse y para hablar.
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val speaker = TtsSpeaker(
            engineFactory = engineFactory,
            focusGateway = focusGateway,
            scope = scope,
            systemLocale = Locale.getDefault(),
        )
        val scheduler = AnnouncerScheduler(
            settingsRepository = settingsRepository,
            playbackStatusSource = playbackStatusSource,
            speaker = speaker,
            clock = clock,
            scope = scope,
        )
        return Session(scope, speaker, scheduler)
    }

    override fun start() {
        if (session != null) return
        val created = createSession()
        session = created

        created.scope.launch { created.scheduler.status.collect { _status.value = it } }
        created.scope.launch { created.speaker.voices.collect { _voices.value = it } }
        created.scope.launch {
            settingsRepository.settings
                .map { it.announcer.voiceName }
                .distinctUntilChanged()
                .collect { created.speaker.selectVoice(it) }
        }

        created.speaker.initialize()
        created.scheduler.start()
        // La voz puede instalarse con la app ya abierta; el servicio no se vuelve a crear.
        created.scope.launch {
            appForegroundSource.returnsToForeground().collect { created.speaker.recheckVoice() }
        }
    }

    override fun stop() {
        val closed = session ?: return
        session = null
        closed.scheduler.stop()
        closed.speaker.release()
        closed.scope.cancel()
        _status.value = AnnouncerStatus(ttsState = TtsState.INITIALIZING)
        _voices.value = emptyList()
    }

    /** CA-11.2: dice la hora actual con los ajustes actuales, suene o no. false si el TTS no está listo. */
    override suspend fun speakTest(): Boolean {
        val speaker = session?.speaker ?: return false
        if (speaker.state.value != TtsState.READY) return false
        val volume = settingsRepository.settings.first().announcer.voiceVolume
        return speaker.speak(timePhrase(LocalDateTime.now(clock).toLocalTime()), volume)
    }
}
