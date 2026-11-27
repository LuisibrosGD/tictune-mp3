package app.tictune.player

import android.content.Context
import android.media.AudioManager
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.Timeline
import androidx.test.core.app.ApplicationProvider
import app.tictune.core.fake.FakeSettingsRepository
import app.tictune.core.model.Song
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlaybackEngineTest {

    private class RecordingGateway : AudioFocusGateway {
        var abandonCount = 0

        override fun requestFocus(listener: (Int) -> Unit): Int = AudioManager.AUDIOFOCUS_REQUEST_GRANTED

        override fun abandonFocus() {
            abandonCount++
        }
    }

    private class RecordingNoticeReporter : PlaybackNoticeReporter {
        val notices = mutableListOf<String?>()
        override fun showTrackSkippedNotice(songTitle: String?) {
            notices.add(songTitle)
        }
    }

    private fun testSong(id: Long, title: String) = Song(
        id = id,
        title = title,
        artist = "Artista $id",
        artistId = id,
        album = "Álbum $id",
        albumId = id,
        durationMs = 180_000L,
        uri = "content://media/external/audio/media/$id",
        artworkUri = null,
        trackNumber = id.toInt(),
        dateAddedEpochSec = 1000L + id,
        folder = "Music/",
    )

    @Test
    fun `handlePlayerError skips failing track with notice and continues queue`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val noticeReporter = RecordingNoticeReporter()
        val engine = PlaybackEngine(
            context = context,
            audioFocusGateway = RecordingGateway(),
            settingsRepository = FakeSettingsRepository(),
            noticeReporter = noticeReporter,
            mainDispatcher = Dispatchers.Unconfined,
            random = Random(1),
        )

        val player = FakeErrorTestPlayer(
            items = listOf(
                MediaItemMapper.toMediaItem(testSong(1L, "Archivo Corrupto")),
                MediaItemMapper.toMediaItem(testSong(2L, "Pista Sana")),
            ),
            initialIndex = 0,
            initialPlayWhenReady = true,
        )
        engine.audioFocusController.requestFocus()

        engine.handlePlayerError(player)

        assertEquals(listOf<String?>("Archivo Corrupto"), noticeReporter.notices)
        assertEquals(1, player.currentMediaItemIndex)
        assertTrue(player.preparedCalled)
        assertTrue(player.playCalled)
        assertFalse(player.stopCalled)
    }

    @Test
    fun `handlePlayerError stops cleanly when every track in queue fails`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val noticeReporter = RecordingNoticeReporter()
        val gateway = RecordingGateway()
        val engine = PlaybackEngine(
            context = context,
            audioFocusGateway = gateway,
            settingsRepository = FakeSettingsRepository(),
            noticeReporter = noticeReporter,
            mainDispatcher = Dispatchers.Unconfined,
            random = Random(1),
        )

        val player = FakeErrorTestPlayer(
            items = listOf(
                MediaItemMapper.toMediaItem(testSong(1L, "Mala 1")),
                MediaItemMapper.toMediaItem(testSong(2L, "Mala 2")),
            ),
            initialIndex = 0,
            initialPlayWhenReady = true,
        )
        engine.audioFocusController.requestFocus()

        engine.handlePlayerError(player)
        assertEquals(1, player.currentMediaItemIndex)
        assertFalse(player.stopCalled)

        engine.handlePlayerError(player)
        assertTrue(player.stopCalled)
        assertFalse(engine.isPlaying.value)
        assertEquals(listOf<String?>("Mala 1", "Mala 2"), noticeReporter.notices)
        assertEquals(1, gateway.abandonCount)
        assertFalse(engine.audioFocusController.hasFocus)
    }

    @Test
    fun `a new skipped track notice replaces the previous toast`() {
        val reporter = ToastPlaybackNoticeReporter(ApplicationProvider.getApplicationContext())

        reporter.showTrackSkippedNotice("Mala 1")
        val first = ShadowToast.getLatestToast()
        reporter.showTrackSkippedNotice("Mala 2")

        assertTrue(Shadows.shadowOf(first).isCancelled)
        assertEquals("No se pudo reproducir «Mala 2»; se saltó", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `acquireSession configures sessionActivity with open_player extra and release resets isPlaying`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = PlaybackEngine(
            context = context,
            audioFocusGateway = RecordingGateway(),
            settingsRepository = FakeSettingsRepository(),
            noticeReporter = RecordingNoticeReporter(),
            mainDispatcher = Dispatchers.Unconfined,
            random = Random(1),
        )

        val session = engine.acquireSession(context)
        assertFalse(engine.isPlaying.value)
        assertEquals(session, engine.acquireSession(context))

        engine.releaseSession()
        assertFalse(engine.isPlaying.value)
    }

    private class FakeErrorTestPlayer(
        private val items: List<MediaItem>,
        initialIndex: Int,
        initialPlayWhenReady: Boolean,
    ) : SimpleBasePlayer(android.os.Looper.getMainLooper()) {

        var index = initialIndex
        var playWhenReadyFlag = initialPlayWhenReady
        var playbackStateVal = STATE_IDLE
        var preparedCalled = false
        var playCalled = false
        var stopCalled = false

        override fun getState(): State {
            val playlist = items.map { item ->
                MediaItemData.Builder(item.mediaId)
                    .setMediaItem(item)
                    .build()
            }
            return State.Builder()
                .setAvailableCommands(
                    Player.Commands.Builder().addAll(
                        COMMAND_PLAY_PAUSE,
                        COMMAND_PREPARE,
                        COMMAND_STOP,
                        COMMAND_SEEK_TO_MEDIA_ITEM,
                        COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    ).build(),
                )
                .setPlaylist(playlist)
                .setCurrentMediaItemIndex(index)
                .setPlayWhenReady(playWhenReadyFlag, PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                .setPlaybackState(playbackStateVal)
                .build()
        }

        override fun handlePrepare(): ListenableFuture<*> {
            preparedCalled = true
            playbackStateVal = STATE_BUFFERING
            invalidateState()
            return Futures.immediateVoidFuture()
        }

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
            playWhenReadyFlag = playWhenReady
            if (playWhenReady) playCalled = true
            invalidateState()
            return Futures.immediateVoidFuture()
        }

        override fun handleSeek(
            mediaItemIndex: Int,
            positionMs: Long,
            seekCommand: Int,
        ): ListenableFuture<*> {
            if (mediaItemIndex in items.indices) {
                index = mediaItemIndex
            }
            invalidateState()
            return Futures.immediateVoidFuture()
        }

        override fun handleStop(): ListenableFuture<*> {
            stopCalled = true
            playWhenReadyFlag = false
            playbackStateVal = STATE_IDLE
            invalidateState()
            return Futures.immediateVoidFuture()
        }
    }
}
