package app.tictune.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

/** Vive lo que la actividad: el escaneo no se cancela al salir de la pantalla de permisos. */
@HiltViewModel
class AppViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    fun onAudioPermissionGranted() {
        viewModelScope.launch { libraryRepository.rescan() }
    }
}
