package app.tictune.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.LibraryRepository
import app.tictune.core.contract.SettingsRepository
import app.tictune.core.model.AnnouncerSettings
import app.tictune.core.model.AppPalette
import app.tictune.core.model.ScanState
import app.tictune.core.model.ThemeMode
import app.tictune.ui.common.asUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface SettingsUiState {
    data object Loading : SettingsUiState
    data class Content(
        val themeMode: ThemeMode,
        val palette: AppPalette,
        val announcer: AnnouncerSettings,
        val excludedFolderCount: Int,
        val isScanning: Boolean,
    ) : SettingsUiState
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        libraryRepository.scanState,
    ) { settings, scanState ->
        SettingsUiState.Content(
            themeMode = settings.themeMode,
            palette = settings.palette,
            announcer = settings.announcer,
            excludedFolderCount = settings.excludedFolders.size,
            isScanning = scanState == ScanState.SCANNING,
        )
    }.asUiState(viewModelScope, SettingsUiState.Loading)

    private val rescans = Channel<Unit>(Channel.BUFFERED)

    /** Emite cuando termina un reescaneo pedido desde esta pantalla (CA-12.3). */
    val rescanFinished: Flow<Unit> = rescans.receiveAsFlow()

    fun onThemeSelected(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun onPaletteSelected(palette: AppPalette) {
        viewModelScope.launch { settingsRepository.setPalette(palette) }
    }

    fun onAnnouncerEnabledChange(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateAnnouncer { it.copy(enabled = enabled) } }
    }

    fun onRescan() {
        viewModelScope.launch {
            libraryRepository.rescan()
            rescans.send(Unit)
        }
    }
}
