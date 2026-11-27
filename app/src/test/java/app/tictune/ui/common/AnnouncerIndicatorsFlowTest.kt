package app.tictune.ui.common

import app.tictune.core.model.AnnouncerSettings
import app.tictune.core.model.AnnouncerStatus
import app.tictune.core.model.AppSettings
import app.tictune.core.model.TtsState
import java.time.LocalDateTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** El indicador en el tiempo: al saltar o buscar, el reproductor deja de sonar unos milisegundos. */
@OptIn(ExperimentalCoroutinesApi::class)
class AnnouncerIndicatorsFlowTest {

    private val next = LocalDateTime.of(2026, 11, 27, 15, 30)
    private val sounding = AnnouncerStatus(
        enabled = true,
        isPlaying = true,
        nextAnnouncementAt = next,
        ttsState = TtsState.READY,
    )
    private val silent = sounding.copy(isPlaying = false, nextAnnouncementAt = null)

    private val settings = MutableStateFlow(AppSettings(announcer = AnnouncerSettings(enabled = true)))
    private val status = MutableStateFlow(sounding)

    private fun TestScope.shownIndicators(): List<AnnouncerIndicator> {
        val shown = mutableListOf<AnnouncerIndicator>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            announcerIndicators(settings, status).collect { shown += it }
        }
        return shown
    }

    @Test
    fun `un corte de unos milisegundos no muestra En pausa`() = runTest {
        val shown = shownIndicators()

        status.value = silent
        advanceTimeBy(150)
        // Al volver a sonar, el servicio publica «sonando» un instante antes de tener la hora.
        status.value = sounding.copy(nextAnnouncementAt = null)
        advanceTimeBy(1)
        status.value = sounding
        advanceTimeBy(1_000)

        assertEquals(listOf(AnnouncerIndicator.Next(next)), shown)
    }

    @Test
    fun `una pausa de verdad se ve a los 500 ms`() = runTest {
        val shown = shownIndicators()

        status.value = silent
        advanceTimeBy(499)
        assertEquals(AnnouncerIndicator.Next(next), shown.last())

        advanceTimeBy(2)
        assertEquals(AnnouncerIndicator.Paused, shown.last())
    }

    @Test
    fun `abrir en pausa no espera`() = runTest {
        status.value = silent

        assertEquals(listOf(AnnouncerIndicator.Paused), shownIndicators())
    }

    @Test
    fun `apagar, quedarse sin voz y cambiar la hora se ven al instante`() = runTest {
        val shown = shownIndicators()
        val later = next.plusMinutes(15)

        status.value = sounding.copy(nextAnnouncementAt = later)
        assertEquals(AnnouncerIndicator.Next(later), shown.last())

        status.value = sounding.copy(ttsState = TtsState.NO_SPANISH_VOICE)
        assertEquals(AnnouncerIndicator.MissingVoice, shown.last())

        status.value = sounding
        settings.value = AppSettings(announcer = AnnouncerSettings(enabled = false))
        assertEquals(AnnouncerIndicator.Off, shown.last())
    }

    @Test
    fun `encender sin musica pasa de Apagado a En pausa sin esperar`() = runTest {
        settings.value = AppSettings()
        status.value = AnnouncerStatus()
        val shown = shownIndicators()

        settings.value = AppSettings(announcer = AnnouncerSettings(enabled = true))

        assertEquals(listOf(AnnouncerIndicator.Off, AnnouncerIndicator.Paused), shown)
    }
}
