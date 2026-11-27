package app.tictune.ui.announcer

import app.cash.turbine.test
import app.tictune.core.fake.FakeSettingsRepository
import app.tictune.core.fake.FakeTimeAnnouncer
import app.tictune.core.model.TtsState
import app.tictune.ui.common.AnnouncerIndicator
import app.tictune.ui.testing.MainDispatcherRule
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AnnouncerSettingsViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val settings = FakeSettingsRepository()
    private val announcer = FakeTimeAnnouncer()
    // Perezoso: el ViewModel se crea cuando la regla ya ha puesto el dispatcher de Main.
    private val viewModel by lazy { AnnouncerSettingsViewModel(settings, announcer) }

    private fun AnnouncerSettingsUiState.content() = this as AnnouncerSettingsUiState.Content

    @Test
    fun `cada cambio se guarda al momento`() = runTest {
        viewModel.uiState.test {
            viewModel.onEnabledChange(true)
            viewModel.onIntervalChange(45)
            viewModel.onAlignChange(false)
            viewModel.onVoiceVolumeChange(0.5f)
            viewModel.onDuckLevelChange(0.2f)
            viewModel.onVoiceSelected("es-es-x-eef-local")

            val shown = expectMostRecentItem().content().settings
            assertEquals(settings.settings.first().announcer, shown)
            assertTrue(shown.enabled)
            assertEquals(45, shown.intervalMinutes)
            assertFalse(shown.alignToClock)
            assertEquals(0.5f, shown.voiceVolume, 0.001f)
            assertEquals(0.2f, shown.musicDuckLevel, 0.001f)
            assertEquals("es-es-x-eef-local", shown.voiceName)
        }
    }

    @Test
    fun `muestra las voces y el proximo anuncio del servicio`() = runTest {
        val next = LocalDateTime.of(2026, 11, 27, 15, 30)
        viewModel.uiState.test {
            viewModel.onEnabledChange(true)
            announcer.setPlaying(true)
            announcer.setNextAnnouncementAt(next)

            val content = expectMostRecentItem().content()
            assertEquals(AnnouncerIndicator.Next(next), content.indicator)
            assertEquals(2, content.voices.size)
            assertFalse(content.missingVoice)
        }
    }

    @Test
    fun `sin voz en espanol se marca`() = runTest {
        viewModel.uiState.test {
            announcer.setTtsState(TtsState.NO_SPANISH_VOICE)

            assertTrue(expectMostRecentItem().content().missingVoice)
        }
    }

    @Test
    fun `un motor con error se trata como falta de voz`() = runTest {
        viewModel.uiState.test {
            announcer.setTtsState(TtsState.ERROR)

            val content = expectMostRecentItem().content()
            assertEquals(AnnouncerIndicator.MissingVoice, content.indicator)
            assertTrue(content.missingVoice)
        }
    }

    @Test
    fun `encendido en los ajustes no dice Apagado mientras el servicio arranca`() = runTest {
        viewModel.uiState.test {
            viewModel.onEnabledChange(true)

            assertEquals(AnnouncerIndicator.Paused, expectMostRecentItem().content().indicator)
        }
    }

    /** CA-11.2: el motor tarda ~0,5 s en arrancar; Probar no se deshabilita, avisa. */
    @Test
    fun `mientras el motor arranca Probar sigue disponible`() = runTest {
        viewModel.uiState.test {
            announcer.setTtsState(TtsState.INITIALIZING)

            assertFalse(expectMostRecentItem().content().missingVoice)
        }
    }

    @Test
    fun `probar avisa solo si la voz no esta lista`() = runTest {
        viewModel.testFailed.test {
            viewModel.onTest()
            expectNoEvents()

            announcer.setTtsState(TtsState.INITIALIZING)
            viewModel.onTest()
            awaitItem()
        }
    }
}
