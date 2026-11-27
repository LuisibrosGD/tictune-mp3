package app.tictune.ui.player

import app.cash.turbine.test
import app.tictune.core.fake.FakePlayerController
import app.tictune.core.fake.FakeTimeAnnouncer
import app.tictune.core.model.RepeatMode
import app.tictune.ui.common.AnnouncerIndicator
import app.tictune.ui.testing.MainDispatcherRule
import app.tictune.ui.testing.TestLibraryRepository
import java.time.LocalDateTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PlayerViewModelsTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val player = FakePlayerController()
    private val announcer = FakeTimeAnnouncer()

    private suspend fun play() = player.playSongs(TestLibraryRepository().allSongs().take(3))

    private fun PlayerUiState.content() = this as PlayerUiState.Content

    private fun MiniPlayerUiState.visible() = this as MiniPlayerUiState.Visible

    @Test
    fun `sin cancion el reproductor esta vacio`() = runTest {
        PlayerViewModel(player, announcer).uiState.test {
            assertEquals(PlayerUiState.Empty, expectMostRecentItem())
        }
    }

    @Test
    fun `repetir cicla apagado, todo y una`() = runTest {
        play()
        val viewModel = PlayerViewModel(player, announcer)
        viewModel.uiState.test {
            assertEquals(RepeatMode.OFF, expectMostRecentItem().content().repeatMode)
            viewModel.onCycleRepeat()
            assertEquals(RepeatMode.ALL, expectMostRecentItem().content().repeatMode)
            viewModel.onCycleRepeat()
            assertEquals(RepeatMode.ONE, expectMostRecentItem().content().repeatMode)
            viewModel.onCycleRepeat()
            assertEquals(RepeatMode.OFF, expectMostRecentItem().content().repeatMode)
        }
    }

    @Test
    fun `aleatorio, pausa y saltos llegan al control`() = runTest {
        play()
        val viewModel = PlayerViewModel(player, announcer)
        viewModel.uiState.test {
            viewModel.onToggleShuffle()
            assertTrue(expectMostRecentItem().content().shuffleEnabled)

            viewModel.onTogglePlayPause()
            assertFalse(expectMostRecentItem().content().isPlaying)

            viewModel.onNext()
            assertEquals(player.queue.value[1].song, expectMostRecentItem().content().song)

            viewModel.onSeek(10_000)
            assertEquals(10_000L, expectMostRecentItem().content().positionMs)

            // A más de 3 s, anterior reinicia la canción.
            viewModel.onPrevious()
            assertEquals(0L, expectMostRecentItem().content().positionMs)
        }
    }

    @Test
    fun `el indicador sigue al estado del anuncio`() = runTest {
        play()
        val next = LocalDateTime.of(2026, 11, 27, 15, 30)
        PlayerViewModel(player, announcer).uiState.test {
            assertEquals(AnnouncerIndicator.Off, expectMostRecentItem().content().indicator)

            announcer.setEnabled(true)
            announcer.setPlaying(true)
            announcer.setNextAnnouncementAt(next)

            assertEquals(AnnouncerIndicator.Next(next), expectMostRecentItem().content().indicator)
        }
    }

    @Test
    fun `el mini player aparece con cancion, avanza y desaparece sin cola`() = runTest {
        val viewModel = MiniPlayerViewModel(player)
        viewModel.uiState.test {
            assertEquals(MiniPlayerUiState.Hidden, expectMostRecentItem())

            play()
            player.seekTo(player.playbackState.value.durationMs / 2)

            val visible = expectMostRecentItem().visible()
            assertTrue(visible.isPlaying)
            assertEquals(0.5f, visible.progress, 0.01f)

            viewModel.onTogglePlayPause()
            assertFalse(expectMostRecentItem().visible().isPlaying)

            viewModel.onNext()
            assertEquals(player.queue.value[1].song, expectMostRecentItem().visible().song)

            repeat(3) { player.removeQueueItem(0) }
            assertEquals(MiniPlayerUiState.Hidden, expectMostRecentItem())
        }
    }
}
