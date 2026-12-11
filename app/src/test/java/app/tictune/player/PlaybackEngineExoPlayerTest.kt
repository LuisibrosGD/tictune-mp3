package app.tictune.player

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Looper
import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import androidx.test.core.app.ApplicationProvider
import app.tictune.core.fake.FakeSettingsRepository
import app.tictune.core.model.RepeatMode
import app.tictune.core.model.Song
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.Duration
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * End to end with the real ExoPlayer and MediaSession of [PlaybackEngine], driven through the
 * [MediaControllerPlayerController] over a real MediaController. Fake players cannot catch the
 * checks and defaults Media3 applies on its own side.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlaybackEngineExoPlayerTest {

    private class CapturingGateway : AudioFocusGateway {
        private var listener: ((Int) -> Unit)? = null

        override fun requestFocus(listener: (Int) -> Unit): Int {
            this.listener = listener
            return AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }

        override fun abandonFocus() = Unit

        fun change(focusChange: Int) {
            checkNotNull(listener).invoke(focusChange)
        }
    }

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val gateway = CapturingGateway()
    private lateinit var engine: PlaybackEngine
    private lateinit var session: MediaSession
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
        controller = MediaControllerPlayerController(
            connector = ServiceMediaControllerConnector(context) {
                session = engine.acquireSession(context)
                session.token
            },
            mainDispatcher = Dispatchers.Main.immediate,
            random = Random(5),
        )
        val uri = Uri.fromFile(silentWav()).toString()
        songs = (1L..5L).map { id -> testSong(id, uri) }
        keepCurrentTrack()
    }

    @After
    fun tearDown() {
        engine.releaseSession()
        idle()
    }

    @Test
    fun `the app controller replaces the queue and plays from the start index`() {
        controller.playSongs(songs, startIndex = 2)

        awaitUntil("playing") { controller.playbackState.value.isPlaying }
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), queueIds())
        assertEquals(2, controller.playbackState.value.currentIndex)
    }

    @Test
    fun `picking a song from a list keeps shuffle on and starts at that song`() {
        controller.playSongs(songs, shuffle = true)
        awaitUntil("shuffle on") { controller.playbackState.value.shuffleEnabled }

        controller.playSongs(songs, startIndex = 3, keepShuffle = true)

        awaitUntil("song 4 playing") { controller.playbackState.value.currentSong?.id == 4L }
        settle()
        assertTrue(controller.playbackState.value.shuffleEnabled)
    }

    @Test
    fun `with shuffle on going next then back then next draws a new song`() {
        val many = (1L..40L).map { songs.first().copy(id = it) }
        controller.playSongs(many, shuffle = true)
        awaitUntil("shuffled") { controller.playbackState.value.shuffleEnabled && controller.queue.value.size == 40 }

        val seen = mutableSetOf<Long>()
        repeat(6) {
            controller.skipToNext()
            settle()
            seen += controller.playbackState.value.currentSong!!.id
            controller.skipToPrevious()
            settle()
            controller.skipToNext()
            settle()
            seen += controller.playbackState.value.currentSong!!.id
        }
        // A fixed order would give the same next song after every "back": at most 2 distinct.
        assertTrue("next song repeats: $seen", seen.size > 4)
    }

    @Test
    fun `a restored queue stays paused on the saved song and minute`() {
        controller.restoreQueue(songs, startIndex = 2, positionMs = 150, shuffle = false, repeatMode = RepeatMode.ONE)

        awaitUntil("restored") { controller.playbackState.value.currentSong?.id == 3L }
        settle()
        assertFalse(controller.playbackState.value.isPlaying)
        assertEquals(150L, controller.playbackState.value.positionMs)
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), queueIds())
    }

    @Test
    fun `the notification offers ten seconds back and forward`() {
        controller.playSongs(songs)
        awaitUntil("playing") { controller.playbackState.value.isPlaying }

        assertEquals(
            listOf(Player.COMMAND_SEEK_BACK, Player.COMMAND_SEEK_FORWARD),
            session!!.mediaButtonPreferences.map { it.playerCommand },
        )
    }

    @Test
    fun `the playback status source follows play and pause`() {
        controller.playSongs(songs)
        awaitUntil("status playing") { engine.isPlaying.value }

        controller.pause()

        awaitUntil("status paused") { !engine.isPlaying.value }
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
        awaitUntil("entry moved") { queueIds() == afterMove }
    }

    @Test
    fun `a new shuffled list with shuffle already on starts at the head of the queue`() {
        controller.playSongs(songs, shuffle = true)
        awaitUntil("first shuffled queue") { controller.playbackState.value.isPlaying }

        repeat(3) { round ->
            val next = songs.map { it.copy(id = it.id + 10 * (round + 1)) }
            controller.playSongs(next, shuffle = true)
            awaitUntil("round $round starts at the head") {
                queueIds().toSet() == next.map { it.id }.toSet() &&
                    controller.playbackState.value.isPlaying
            }
            settle()
            assertEquals(0, controller.playbackState.value.currentIndex)
        }
    }

    @Test
    fun `session previous restarts the song above 3s and goes back at or below it`() {
        controller.playSongs(songs, startIndex = 2)
        awaitUntil("playing") { controller.playbackState.value.isPlaying }
        controller.pause()
        awaitUntil("paused") { !session.player.playWhenReady }

        controller.seekTo(10_000L)
        awaitUntil("seeked") { session.player.currentPosition >= 10_000L }
        session.player.seekToPrevious()
        awaitUntil("restarted") { session.player.currentPosition < 3_000L }
        assertEquals(2, session.player.currentMediaItemIndex)

        session.player.seekToPrevious()
        awaitUntil("went back") { session.player.currentMediaItemIndex == 1 }
    }

    @Test
    fun `disconnecting the headphones pauses the music`() {
        controller.playSongs(songs)
        awaitUntil("playing") { controller.playbackState.value.isPlaying }

        disconnectHeadphones()

        awaitUntil("paused") { !session.player.playWhenReady }
    }

    @Test
    fun `headphones disconnected during a transient focus loss stay paused when focus returns`() {
        controller.playSongs(songs)
        awaitUntil("playing") { controller.playbackState.value.isPlaying }
        gateway.change(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        awaitUntil("paused by focus") { !controller.playbackState.value.isPlaying }

        disconnectHeadphones()
        settle()
        gateway.change(AudioManager.AUDIOFOCUS_GAIN)
        settle()

        assertFalse(session.player.playWhenReady)
    }

    @Test
    fun `a released session empties the state and the next command reconnects`() {
        controller.playSongs(songs)
        awaitUntil("playing") { controller.playbackState.value.isPlaying }

        engine.releaseSession()
        awaitUntil("state cleared") {
            controller.queue.value.isEmpty() && controller.playbackState.value.currentSong == null
        }

        keepCurrentTrack()
        controller.playSongs(songs, startIndex = 1)
        awaitUntil("playing on the new session") {
            controller.playbackState.value.isPlaying && controller.playbackState.value.currentIndex == 1
        }
    }

    /**
     * Robolectric's audio output consumes a track at machine speed, so a playing track ends within
     * milliseconds; repeating it keeps the current index still.
     */
    private fun keepCurrentTrack() = controller.setRepeatMode(RepeatMode.ONE)

    private fun disconnectHeadphones() {
        context.sendBroadcast(Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
    }

    private fun queueIds(): List<Long> = controller.queue.value.map { it.song.id }

    /**
     * Runs the main looper and moves Robolectric's clock forward: ExoPlayer schedules its work with
     * delays, which never fire on a frozen clock.
     */
    private fun idle() = Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(10))

    /** Lets the playback thread and the main looper deliver whatever is already pending. */
    private fun settle() = repeat(30) {
        idle()
        Thread.sleep(10)
    }

    private fun awaitUntil(what: String, condition: () -> Boolean) {
        // Holgado a propósito: es ExoPlayer real con reloj real y solo se agota cuando de verdad falla.
        val deadline = System.nanoTime() + 20_000_000_000L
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

    /** 60 s of 8 kHz mono PCM silence, so there is room to seek past the 3 s threshold. */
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
