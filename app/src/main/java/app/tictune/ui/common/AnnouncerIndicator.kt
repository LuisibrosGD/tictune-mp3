package app.tictune.ui.common

import app.tictune.core.model.AnnouncerStatus
import app.tictune.core.model.AppSettings
import app.tictune.core.model.TtsState
import java.time.LocalDateTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformLatest

/** Lo que tarda como mucho el reproductor en volver a sonar tras saltar o buscar. */
private const val PAUSE_GRACE_MS = 500L

/** Los cuatro estados de «Decir la hora» que muestran el reproductor y P11 (CA-9.5). */
sealed interface AnnouncerIndicator {
    data class Next(val at: LocalDateTime) : AnnouncerIndicator
    data object Paused : AnnouncerIndicator
    data object Off : AnnouncerIndicator
    data object MissingVoice : AnnouncerIndicator
}

/**
 * [enabled] sale de los ajustes y no de `status.enabled`, que es `false` mientras el servicio no
 * arranca y después de pararse: encendido, el reloj nunca debe decir «apagado».
 */
fun announcerIndicator(enabled: Boolean, status: AnnouncerStatus): AnnouncerIndicator {
    val next = status.nextAnnouncementAt
    return when {
        status.ttsState == TtsState.NO_SPANISH_VOICE || status.ttsState == TtsState.ERROR ->
            AnnouncerIndicator.MissingVoice
        !enabled -> AnnouncerIndicator.Off
        status.isPlaying && next != null -> AnnouncerIndicator.Next(next)
        else -> AnnouncerIndicator.Paused
    }
}

/** El indicador a lo largo del tiempo, igual para el reproductor y P11. */
fun announcerIndicators(
    settings: Flow<AppSettings>,
    status: Flow<AnnouncerStatus>,
): Flow<AnnouncerIndicator> =
    combine(settings, status) { app, current -> announcerIndicator(app.announcer.enabled, current) }
        // Antes: una pausa repetida no reinicia la espera. Después: la hora retenida no se repite.
        .distinctUntilChanged()
        .holdingNextThroughShortPauses()
        .distinctUntilChanged()

/**
 * Al saltar o buscar, la música se detiene unos milisegundos: «en pausa» solo sustituye a la hora
 * si dura. Los demás cambios pasan al momento.
 */
@OptIn(ExperimentalCoroutinesApi::class)
private fun Flow<AnnouncerIndicator>.holdingNextThroughShortPauses(): Flow<AnnouncerIndicator> = flow {
    var shown: AnnouncerIndicator? = null
    transformLatest { indicator ->
        if (indicator == AnnouncerIndicator.Paused && shown is AnnouncerIndicator.Next) delay(PAUSE_GRACE_MS)
        shown = indicator
        emit(indicator)
    }.collect { emit(it) }
}
