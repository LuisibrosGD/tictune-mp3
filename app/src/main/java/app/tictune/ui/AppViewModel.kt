package app.tictune.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** Vive lo que la actividad: un escaneo no se cancela al salir de la pantalla que lo pidió. */
@HiltViewModel
class AppViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    private val rescans = Channel<Unit>(Channel.BUFFERED)

    /** Emite cuando termina un reescaneo pedido desde Ajustes (CA-12.3). */
    val rescanFinished: Flow<Unit> = rescans.receiveAsFlow()

    fun onAudioPermissionGranted() {
        viewModelScope.launch { libraryRepository.rescan() }
    }

    fun onRescanRequested() {
        viewModelScope.launch {
            libraryRepository.rescan()
            rescans.send(Unit)
        }
    }
}
