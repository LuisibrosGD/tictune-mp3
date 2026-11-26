package app.tictune.ui.permissions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class PermissionsViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    fun onPermissionGranted() {
        viewModelScope.launch {
            libraryRepository.rescan()
        }
    }
}