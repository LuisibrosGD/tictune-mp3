package app.tictune.ui

import app.cash.turbine.test
import app.tictune.core.contract.LibraryRepository
import app.tictune.ui.testing.MainDispatcherRule
import app.tictune.ui.testing.TestLibraryRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AppViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val library = TestLibraryRepository()

    @Test
    fun `conceder el permiso reescanea una sola vez y sin avisar`() = runTest {
        val viewModel = AppViewModel(library)

        viewModel.rescanFinished.test {
            viewModel.onAudioPermissionGranted()

            expectNoEvents()
        }
        assertEquals(1, library.rescans)
    }

    @Test
    fun `reescanear desde Ajustes avisa cuando termina, aunque nadie espere en la pantalla`() = runTest {
        val scan = CompletableDeferred<Unit>()
        val slow = object : LibraryRepository by library {
            override suspend fun rescan() {
                scan.await()
                library.rescan()
            }
        }
        val viewModel = AppViewModel(slow)

        viewModel.onRescanRequested()
        scan.complete(Unit)

        // El aviso queda pendiente hasta que alguien lo recoja.
        viewModel.rescanFinished.test { awaitItem() }
        assertEquals(1, library.rescans)
    }
}
