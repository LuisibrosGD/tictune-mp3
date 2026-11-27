package app.tictune.ui.settings

import app.cash.turbine.test
import app.tictune.core.fake.FakeSettingsRepository
import app.tictune.core.model.AppPalette
import app.tictune.core.model.ScanState
import app.tictune.core.model.ThemeMode
import app.tictune.ui.testing.MainDispatcherRule
import app.tictune.ui.testing.TestLibraryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsViewModelsTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val settings = FakeSettingsRepository()
    private val library = TestLibraryRepository()

    private fun SettingsUiState.content() = this as SettingsUiState.Content

    private fun ExcludedFoldersUiState.content() = this as ExcludedFoldersUiState.Content

    @Test
    fun `elegir una paleta la guarda y el estado la refleja`() = runTest {
        val viewModel = SettingsViewModel(settings, library)
        viewModel.uiState.test {
            assertEquals(AppPalette.COBRE, expectMostRecentItem().content().palette)

            viewModel.onPaletteSelected(AppPalette.MENTA)

            assertEquals(AppPalette.MENTA, expectMostRecentItem().content().palette)
        }
        assertEquals(AppPalette.MENTA, settings.settings.first().palette)
    }

    @Test
    fun `el tema y el interruptor de decir la hora se guardan`() = runTest {
        val viewModel = SettingsViewModel(settings, library)
        viewModel.uiState.test {
            viewModel.onThemeSelected(ThemeMode.DARK)
            viewModel.onAnnouncerEnabledChange(true)

            val content = expectMostRecentItem().content()
            assertEquals(ThemeMode.DARK, content.themeMode)
            assertTrue(content.announcer.enabled)
        }
    }

    @Test
    fun `reescanear avisa al terminar y el progreso sigue al escaneo`() = runTest {
        val viewModel = SettingsViewModel(settings, library)
        viewModel.uiState.test {
            library.scanState.value = ScanState.SCANNING
            assertTrue(expectMostRecentItem().content().isScanning)

            viewModel.rescanFinished.test {
                viewModel.onRescan()
                awaitItem()
            }
            assertEquals(1, library.rescans)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `excluir una carpeta la guarda y volver a tocarla la incluye`() = runTest {
        val viewModel = ExcludedFoldersViewModel(settings, library)
        viewModel.uiState.test {
            val folder = "Music/Notas de voz/"

            viewModel.onFolderToggle(folder)
            assertEquals(listOf(false, true), expectMostRecentItem().content().folders.map { it.excluded })
            assertEquals(setOf(folder), settings.settings.first().excludedFolders)

            viewModel.onFolderToggle(folder)
            assertEquals(listOf(false, false), expectMostRecentItem().content().folders.map { it.excluded })
        }
    }
}
