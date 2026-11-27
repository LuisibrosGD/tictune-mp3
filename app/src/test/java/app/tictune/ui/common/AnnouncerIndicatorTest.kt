package app.tictune.ui.common

import app.tictune.core.model.AnnouncerStatus
import app.tictune.core.model.TtsState
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class AnnouncerIndicatorTest {

    private val next = LocalDateTime.of(2026, 11, 27, 15, 30)
    private val sounding = AnnouncerStatus(
        enabled = true,
        isPlaying = true,
        nextAnnouncementAt = next,
        ttsState = TtsState.READY,
    )

    @Test
    fun `activado y sonando muestra el proximo anuncio`() {
        assertEquals(AnnouncerIndicator.Next(next), announcerIndicator(sounding))
    }

    @Test
    fun `activado y en pausa`() {
        val status = sounding.copy(isPlaying = false, nextAnnouncementAt = null)

        assertEquals(AnnouncerIndicator.Paused, announcerIndicator(status))
    }

    @Test
    fun `desactivado`() {
        val status = sounding.copy(enabled = false, nextAnnouncementAt = null)

        assertEquals(AnnouncerIndicator.Off, announcerIndicator(status))
    }

    @Test
    fun `sin voz en espanol manda sobre los demas estados`() {
        val status = sounding.copy(ttsState = TtsState.NO_SPANISH_VOICE)

        assertEquals(AnnouncerIndicator.MissingVoice, announcerIndicator(status))
        assertEquals(AnnouncerIndicator.MissingVoice, announcerIndicator(status.copy(enabled = false)))
    }

    @Test
    fun `un motor con error se avisa como falta de voz`() {
        assertEquals(
            AnnouncerIndicator.MissingVoice,
            announcerIndicator(sounding.copy(ttsState = TtsState.ERROR)),
        )
    }

    @Test
    fun `mientras el motor arranca se respeta el estado del anuncio`() {
        assertEquals(
            AnnouncerIndicator.Off,
            announcerIndicator(AnnouncerStatus(ttsState = TtsState.INITIALIZING)),
        )
    }
}
