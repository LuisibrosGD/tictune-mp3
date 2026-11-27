package app.tictune.ui

import app.tictune.ui.testing.MainDispatcherRule
import app.tictune.ui.testing.TestLibraryRepository
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AppViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @Test
    fun `conceder el permiso reescanea una sola vez`() {
        val library = TestLibraryRepository()

        AppViewModel(library).onAudioPermissionGranted()

        assertEquals(1, library.rescans)
    }
}
