package app.tictune.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.core.app.ActivityScenario
import app.tictune.core.fake.FakePlayerController
import app.tictune.core.fake.FakePlaylistRepository
import app.tictune.core.fake.FakeSettingsRepository
import app.tictune.ui.common.LocalMessages
import app.tictune.ui.common.Messages
import app.tictune.ui.preview.TicTunePreview
import app.tictune.ui.songmenu.SongDestinations
import app.tictune.ui.songmenu.SongMenuViewModel
import app.tictune.ui.songs.SongsRoute
import app.tictune.ui.songs.SongsViewModel
import app.tictune.ui.testing.TestLibraryRepository
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Rotar recrea la actividad: la selección tiene que seguir ahí (CA-S.6). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "h800dp")
class SongSelectionRotationTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val library = TestLibraryRepository()

    private fun ComponentActivity.showSongs() = setContent {
        val messages = Messages(SnackbarHostState(), rememberCoroutineScope())
        CompositionLocalProvider(LocalMessages provides messages) {
            TicTunePreview {
                // Como con Hilt: los ViewModels son de la actividad y sobreviven a la recreación.
                SongsRoute(
                    onSearch = {},
                    onSettings = {},
                    destinations = SongDestinations(onAlbum = {}, onArtist = {}),
                    viewModel = viewModel {
                        SongsViewModel(library, FakeSettingsRepository(), FakePlayerController())
                    },
                    songMenu = viewModel {
                        SongMenuViewModel(FakePlaylistRepository(library), SavedStateHandle())
                    },
                )
            }
        }
    }

    @Test
    fun `la seleccion sobrevive a la recreacion de la actividad`() {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.showSongs() }
            compose.onNodeWithText("Acordes de humo").performTouchInput { longClick() }
            compose.onNodeWithText("1 seleccionada").assertExists()

            scenario.recreate()
            scenario.onActivity { it.showSongs() }
            compose.waitForIdle()

            compose.onNodeWithText("1 seleccionada").assertExists()
        }
    }
}
