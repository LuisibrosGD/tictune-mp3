package app.tictune.player

import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.test.core.app.ApplicationProvider
import app.tictune.core.fake.FakeSettingsRepository
import app.tictune.core.model.Song
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * End to end with the real ExoPlayer and MediaSession of [PlaybackEngine], driven through the
 * [MediaControllerPlayerController] over a real [MediaController]. Fake players cannot catch the
 * checks Media3 makes on its own state.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlaybackEngineExoPlayerTest {

    private class CapturingGateway : AudioFocusGateway {
        override fun requestFocus(listener: (Int) -> Unit): Int = AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        override fun abandonFocus() = Unit
    }

    private class SessionConnector(
        private val context: Context,
        private val session: MediaSession,
    ) : MediaControllerConnector {
        var mediaController: MediaController? = null
        private var requested = false

        override fun connectAsync(listener: (Player) -> Unit) {
            if (requested) return
            requested = true
            val future = MediaController.Builder(context, session.token).buildAsync()
            future.addListener(
                {
                    val connected = future.get()
                    mediaController = connected
                    listener(connected)
                },
                context.mainExecutor,
            )
        }

        override fun sendCustomCommand(player: Player, action: String, args: Bundle) {
            (player as MediaController).sendCustomCommand(SessionCommand(action, Bundle.EMPTY), args)
        }
    }

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val gateway = CapturingGateway()
    private lateinit var engine: PlaybackEngine
    private lateinit var connector: SessionConnector
    private lateinit var controller: MediaControllerPlayerController
    private lateinit var songs: List<Song>

    @Before
    fun setUp() {
        engine = PlaybackEngine(
            context = context,
            audioFocusGateway = gateway,
            settingsRepository = FakeSettingsRepository(),
            noticeReporter = object : PlaybackNoticeReporter {
                override fun showTrackSkippedNotice(songTitle: String?) = Unit
            },
            mainDispatcher = Dispatchers.Unconfined,
            random = Random(3),
        )
        connector = SessionConnector(context, engine.acquireSession(context))
        controller = MediaControllerPlayerController(
            connector = connector,
            mainDispatcher = Dispatchers.Main.immediate,
            random = Random(5),
        )
        val uri = Uri.fromFile(silentWav()).toString()
        songs = (1L..5L).map { id -> testSong(id, uri) }
        awaitUntil("controller connected") { connector.mediaController != null }
    }

    @After
    fun tearDown() {
        connector.mediaController?.release()
        engine.releaseSession()
        idle()
    }

    @Test
    fun `removing and then moving a queue entry with shuffle on keeps the play order`() {
        controller.playSongs(songs, shuffle = true)
        awaitUntil("shuffled queue") {
            controller.queue.value.size == 5 && controller.playbackState.value.shuffleEnabled
        }
        val initial = queueIds()

        controller.removeQueueItem(1)
        awaitUntil("entry removed") { controller.queue.value.size == 4 }
        val afterRemove = initial.toMutableList().apply { removeAt(1) }
        assertEquals(afterRemove, queueIds())

        controller.moveQueueItem(3, 1)
        val afterMove = afterRemove.toMutableList().apply { add(1, removeAt(3)) }
        awaitUntil("entry moved, queue is ${queueIds()}") { queueIds() == afterMove }
    }

    private fun queueIds(): List<Long> = controller.queue.value.map { it.song.id }

    private fun idle() = Shadows.shadowOf(Looper.getMainLooper()).idle()

    private fun awaitUntil(what: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 5_000_000_000L
        while (System.nanoTime() < deadline) {
            idle()
            if (condition()) return
            Thread.sleep(10)
        }
        throw AssertionError("Timed out waiting for: $what")
    }

    private fun testSong(id: Long, uri: String) = Song(
        id = id,
        title = "Canción $id",
        artist = "Artista $id",
        artistId = id,
        album = "Álbum $id",
        albumId = id,
        durationMs = 60_000L,
        uri = uri,
        artworkUri = null,
        trackNumber = id.toInt(),
        dateAddedEpochSec = 1000L + id,
        folder = "Music/",
    )

    /** 60 s of 8 kHz mono PCM silence: long enough that no test sees the track end. */
    private fun silentWav(): File {
        val dataSize = 8_000 * 2 * 60
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVEfmt ".toByteArray())
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(8_000)
            putInt(16_000)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(dataSize)
        }
        return File(context.cacheDir, "silencio.wav").apply {
            writeBytes(header.array() + ByteArray(dataSize))
        }
    }
}
