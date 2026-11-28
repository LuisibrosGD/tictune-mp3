package app.tictune.timeannouncer

import app.tictune.core.contract.PlaybackStatusSource
import app.tictune.core.contract.SettingsRepository
import app.tictune.core.model.AnnouncerSettings
import app.tictune.core.model.AnnouncerStatus
import app.tictune.core.model.TtsState
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Lo mínimo que el scheduler necesita del TTS para poder hablar y mirar si ya está hablando. */
internal interface AnnouncerSpeaker {
    val state: StateFlow<TtsState>
    fun isSpeaking(): Boolean
    fun speak(text: String, volume: Float): Boolean
}

/**
 * Reglas 1–10 de SPEC §5.1. Combina ajustes e `isPlaying`, calcula el próximo objetivo y, solo
 * mientras suena música, espera a que llegue para decir la hora. El scope y el `Clock` los inyecta
 * el servicio; el scheduler no es dueño de corrutinas ajenas.
 */
internal class AnnouncerScheduler(
    private val settingsRepository: SettingsRepository,
    private val playbackStatusSource: PlaybackStatusSource,
    private val speaker: AnnouncerSpeaker,
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val random: Random = Random.Default,
) {
    private val _status = MutableStateFlow(AnnouncerStatus())
    val status: StateFlow<AnnouncerStatus> = _status.asStateFlow()

    private val _nextAnnouncementAt = MutableStateFlow<LocalDateTime?>(null)
    val nextAnnouncementAt: StateFlow<LocalDateTime?> = _nextAnnouncementAt.asStateFlow()

    private val musicTime = MusicTimeAccount()
    private var settings = AnnouncerSettings()
    private var isPlaying = false
    private var loopJob: Job? = null
    private var started = false

    /**
     * Último objetivo ya resuelto: el despertar nunca puede volver a caer en él. Se guarda como
     * instante porque su hora local deja de valer si cambia la zona.
     */
    private var lastTarget: Instant? = null

    fun start() {
        if (started) return
        started = true
        scope.launch {
            speaker.state.collect { publishStatus() }
        }
        scope.launch {
            settingsRepository.settings.collect { appSettings ->
                applySettings(appSettings.announcer)
            }
        }
        scope.launch {
            playbackStatusSource.isPlaying.collect { playing ->
                applyPlaying(playing)
            }
        }
    }

    fun stop() {
        started = false
        loopJob?.cancel()
        loopJob = null
        musicTime.reset(nowEpochMs())
        lastTarget = null
        _nextAnnouncementAt.value = null
        publishStatus()
    }

    private fun applySettings(announcer: AnnouncerSettings) {
        val previous = settings
        settings = announcer
        val scheduleChanged = previous.enabled != announcer.enabled ||
            previous.alignToClock != announcer.alignToClock ||
            previous.intervalMinutes != announcer.intervalMinutes
        // Regla 5: cambiar ajustes recalcula; en modo no alineado la cuenta vuelve al intervalo completo.
        if (scheduleChanged) {
            lastTarget = null
            if (!announcer.alignToClock) {
                musicTime.reset(nowEpochMs())
            }
        }
        reschedule()
    }

    private fun applyPlaying(playing: Boolean) {
        if (playing == isPlaying) return
        isPlaying = playing
        musicTime.setPlaying(playing, nowEpochMs())
        // Empezar a sonar no arrastra el objetivo de la sesión anterior (regla 2).
        if (playing) {
            lastTarget = null
        }
        reschedule()
    }

    private fun reschedule() {
        publishStatus()
        loopJob?.cancel()
        loopJob = null
        if (!settings.enabled || !isPlaying) {
            _nextAnnouncementAt.value = null
            publishStatus()
            return
        }
        loopJob = scope.launch { runLoop() }
    }

    private suspend fun runLoop() {
        while (currentCoroutineContext().isActive) {
            if (!settings.enabled || !playbackStatusSource.isPlaying.value) return

            val zone = clock.zone
            val target = computeTarget()
            _nextAnnouncementAt.value = target
            publishStatus()

            val targetInstant = target.atZone(zone).toInstant()
            val waitMs = Duration.between(clock.instant(), targetInstant).toMillis()
            if (waitMs > MAX_WAIT_MS) {
                // Regla 6: espera como máximo 30 s y recalcula con el reloj en cada despertar.
                delay(MAX_WAIT_MS)
                continue
            }
            if (waitMs > 0L) {
                delay(waitMs)
            }

            // Regla 6: si la zona cambió durante la espera, el objetivo era de la zona anterior.
            if (clock.zone != zone) continue

            val lateMs = Duration.between(targetInstant, clock.instant()).toMillis()
            // El objetivo queda consumido aunque el anuncio se salte.
            lastTarget = targetInstant
            if (lateMs > LATE_TOLERANCE_MS) {
                // Regla 6: más de 60 s tarde (dispositivo dormido) → se salta ese anuncio.
                if (!settings.alignToClock) {
                    musicTime.reset(nowEpochMs())
                }
                continue
            }
            announce(target)
            if (!settings.alignToClock) {
                musicTime.reset(nowEpochMs())
            }
        }
    }

    private fun announce(target: LocalDateTime) {
        // Regla 9: justo antes de hablar se vuelve a comprobar que suena.
        if (!settings.enabled || !playbackStatusSource.isPlaying.value) return
        // Regla 7: sin solapes.
        if (speaker.isSpeaking()) return
        // CA-T.11: sin voz en español no se anuncia.
        if (speaker.state.value != TtsState.READY) return

        // Regla 8: la hora del disparo truncada al minuto; el margen de ±2 s no debe cambiar el minuto.
        val phrase = timePhrase(target.toLocalTime(), random)
        speaker.speak(phrase, settings.voiceVolume)
        publishStatus()
    }

    private fun computeTarget(): LocalDateTime {
        val now = LocalDateTime.now(clock)
        if (settings.alignToClock) {
            val candidate = nextAligned(now, settings.intervalMinutes)
            val last = lastTarget?.let { LocalDateTime.ofInstant(it, clock.zone) }
            return if (last != null && candidate <= last) {
                nextAligned(last, settings.intervalMinutes)
            } else {
                candidate
            }
        }
        val remainingMs = musicTime.remainingMs(nowEpochMs(), settings.intervalMinutes)
        return now.plusNanos(Duration.ofMillis(remainingMs).toNanos())
    }

    private fun publishStatus() {
        _status.value = AnnouncerStatus(
            enabled = settings.enabled,
            isPlaying = isPlaying,
            nextAnnouncementAt = if (settings.enabled && isPlaying) _nextAnnouncementAt.value else null,
            ttsState = speaker.state.value,
        )
    }

    private fun nowEpochMs(): Long = clock.millis()

    companion object {
        const val MAX_WAIT_MS = 30_000L
        const val LATE_TOLERANCE_MS = 60_000L
    }
}
