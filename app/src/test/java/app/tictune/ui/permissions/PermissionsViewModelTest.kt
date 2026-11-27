package app.tictune.ui.permissions

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionsViewModelTest {

    private val viewModel = PermissionsViewModel(SavedStateHandle())

    private val step get() = viewModel.uiState.value.step

    @Test
    fun `en API 32 o menor conceder el audio termina`() {
        viewModel.onAudioRequested()
        viewModel.onAudioResult(granted = true, needsNotifications = false, canAskAgain = false)

        assertEquals(PermissionStep.DONE, step)
    }

    @Test
    fun `en API 33 despues del audio se piden las notificaciones`() {
        viewModel.onAudioRequested()
        viewModel.onAudioResult(granted = true, needsNotifications = true, canAskAgain = false)
        assertEquals(PermissionStep.ASK_NOTIFICATIONS, step)

        viewModel.onNotificationsRequested()
        // Volver del diálogo de audio no debe saltarse el de notificaciones.
        viewModel.onResume(audioGranted = true)
        assertEquals(PermissionStep.WAITING_NOTIFICATIONS, step)

        viewModel.onNotificationsResult()
        assertEquals(PermissionStep.DONE, step)
    }

    @Test
    fun `negar el audio muestra el estado denegado`() {
        viewModel.onAudioRequested()
        viewModel.onAudioResult(granted = false, needsNotifications = true, canAskAgain = true)

        assertTrue(viewModel.uiState.value.denied)
        assertTrue(viewModel.uiState.value.canAskAgain)
        assertEquals(PermissionStep.IDLE, step)
    }

    @Test
    fun `si el sistema ya no deja pedirlo no se ofrece intentar de nuevo`() {
        viewModel.onAudioRequested()
        viewModel.onAudioResult(granted = false, needsNotifications = true, canAskAgain = false)

        assertFalse(viewModel.uiState.value.canAskAgain)
    }

    @Test
    fun `conceder desde los ajustes del sistema entra al volver`() {
        viewModel.onResume(audioGranted = true)

        assertEquals(PermissionStep.DONE, step)
    }

    @Test
    fun `volver sin permiso no hace nada`() {
        viewModel.onResume(audioGranted = false)

        assertEquals(PermissionStep.IDLE, step)
    }
}
