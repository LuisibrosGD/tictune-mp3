package app.tictune.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.LibraryRepository
import app.tictune.core.contract.SettingsRepository
import app.tictune.ui.common.asUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class FolderItem(val path: String, val excluded: Boolean)

sealed interface ExcludedFoldersUiState {
    data object Loading : ExcludedFoldersUiState
    data class Content(val folders: List<FolderItem>) : ExcludedFoldersUiState
}

@HiltViewModel
class ExcludedFoldersViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    libraryRepository: LibraryRepository,
) : ViewModel() {

    val uiState: StateFlow<ExcludedFoldersUiState> = combine(
        libraryRepository.observeFolders(),
        settingsRepository.settings,
    ) { folders, settings ->
        ExcludedFoldersUiState.Content(
            folders.map { FolderItem(it, excluded = it in settings.excludedFolders) },
        )
    }.asUiState(viewModelScope, ExcludedFoldersUiState.Loading)

    private val writes = Mutex()

    fun onFolderToggle(path: String) {
        viewModelScope.launch {
            // Dos toques seguidos no deben partir del mismo conjunto.
            writes.withLock {
                val excluded = settingsRepository.settings.first().excludedFolders
                settingsRepository.setExcludedFolders(
                    if (path in excluded) excluded - path else excluded + path,
                )
            }
        }
    }
}
