package app.tictune.ui.permissions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class PermissionStep {
    IDLE,
    REQUESTING_AUDIO,
    ASK_NOTIFICATIONS,
    WAITING_NOTIFICATIONS,

    /** Hay permiso de audio: toca entrar en la biblioteca, una sola vez. */
    DONE,
}

data class PermissionsUiState(
    val step: PermissionStep = PermissionStep.IDLE,
    val denied: Boolean = false,
    val canAskAgain: Boolean = false,
)

@HiltViewModel
class PermissionsViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val state = MutableStateFlow(
        PermissionsUiState(
            denied = savedStateHandle[KEY_DENIED] ?: false,
            canAskAgain = savedStateHandle[KEY_CAN_ASK_AGAIN] ?: false,
        ),
    )
    val uiState: StateFlow<PermissionsUiState> = state.asStateFlow()

    fun onAudioRequested() {
        state.update { it.copy(step = PermissionStep.REQUESTING_AUDIO) }
    }

    fun onAudioResult(granted: Boolean, needsNotifications: Boolean, canAskAgain: Boolean) {
        savedStateHandle[KEY_DENIED] = !granted
        savedStateHandle[KEY_CAN_ASK_AGAIN] = canAskAgain
        val step = when {
            !granted -> PermissionStep.IDLE
            needsNotifications -> PermissionStep.ASK_NOTIFICATIONS
            else -> PermissionStep.DONE
        }
        state.update { PermissionsUiState(step, denied = !granted, canAskAgain = canAskAgain) }
    }

    fun onNotificationsRequested() {
        state.update { it.copy(step = PermissionStep.WAITING_NOTIFICATIONS) }
    }

    /** La respuesta no importa: negar las notificaciones no bloquea (CA-1.3). */
    fun onNotificationsResult() {
        state.update { it.copy(step = PermissionStep.DONE) }
    }

    /** Cubre el permiso concedido desde los ajustes del sistema (CA-1.5). */
    fun onResume(audioGranted: Boolean) {
        if (audioGranted && state.value.step == PermissionStep.IDLE) {
            state.update { it.copy(step = PermissionStep.DONE) }
        }
    }

    private companion object {
        const val KEY_DENIED = "denied"
        const val KEY_CAN_ASK_AGAIN = "canAskAgain"
    }
}
