package app.tictune.ui.common

import app.tictune.core.model.AnnouncerStatus
import app.tictune.core.model.TtsState
import java.time.LocalDateTime

/** Los cuatro estados de «Decir la hora» que muestran el reproductor y P11 (CA-9.5). */
sealed interface AnnouncerIndicator {
    data class Next(val at: LocalDateTime) : AnnouncerIndicator
    data object Paused : AnnouncerIndicator
    data object Off : AnnouncerIndicator
    data object MissingVoice : AnnouncerIndicator
}

fun announcerIndicator(status: AnnouncerStatus): AnnouncerIndicator {
    val next = status.nextAnnouncementAt
    return when {
        status.ttsState == TtsState.NO_SPANISH_VOICE || status.ttsState == TtsState.ERROR ->
            AnnouncerIndicator.MissingVoice
        !status.enabled -> AnnouncerIndicator.Off
        status.isPlaying && next != null -> AnnouncerIndicator.Next(next)
        else -> AnnouncerIndicator.Paused
    }
}
