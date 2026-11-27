package app.tictune.player

import android.os.Bundle
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import app.tictune.core.model.RepeatMode
import app.tictune.core.model.Song
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlin.random.Random
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaControllerPlayerControllerTest {

    private fun song(id: Long, title: String = "Canción $id") = Song(
        id = id,
        title = title,
        artist = "Artista $id",
        artistId = id,
        album = "Álbum $id",
        albumId = id,
        durationMs = 200_000L,
        uri = "content://media/external/audio/media/$id",
        artworkUri = null,
        trackNumber = id.toInt(),
        dateAddedEpochSec = 1_700_000_000L + id,
        folder = "Music/",
    )

    private class FakeConnector(
        private val player: FakeQueuePlayer,
        autoConnect: Boolean = true,
    ) : MediaControllerConnector {
        private var pendingListener: ((Player) -> Unit)? = null
        val customCommands = mutableListOf<Pair<String, Bundle>>()
        private var connected = false
        private val shouldAutoConnect = autoConnect

        override fun connectAsync(onConnected: (Player) -> Unit, onDisconnected: () -> Unit) {
            if (connected) return
            pendingListener = onConnected
            if (shouldAutoConnect) {
                completeConnection()
            }
        }

        fun completeConnection() {
            val listener = pendingListener ?: return
            connected = true
            pendingListener = null
            listener(player)
        }

        override fun sendCustomCommand(player: Player, action: String, args: Bundle) {
            customCommands += action to args
            if (action == PlaybackEngine.ACTION_MOVE_PLAY_ORDER) {
                val from = args.getInt(PlaybackEngine.EXTRA_FROM_INDEX)
                val to = args.getInt(PlaybackEngine.EXTRA_TO_INDEX)
                this.player.moveShuffledPlayOrder(from, to)
            }
        }
    }

    @Test
    fun `commands issued before connection complete execute in order once connected`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val fakePlayer = FakeQueuePlayer()
        val connector = FakeConnector(fakePlayer, autoConnect = false)
        val controller = MediaControllerPlayerController(
            connector = connector,
            mainDispatcher = dispatcher,
            random = Random(42),
            positionPollIntervalMs = 250L,
            externalScope = backgroundScope,
        )

        val songs = listOf(song(1), song(2), song(3))
        controller.playSongs(songs, startIndex = 1, shuffle = false)
        controller.setRepeatMode(RepeatMode.ALL)
        runCurrent()

        // Before connection finishes, nothing executed yet
        assertEquals(0, fakePlayer.mediaItemCount)

        connector.completeConnection()
        runCurrent()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertEquals(3, controller.queue.value.size)
        assertEquals(1, controller.playbackState.value.currentIndex)
        assertEquals(2L, controller.playbackState.value.currentSong?.id)
        assertEquals(RepeatMode.ALL, controller.playbackState.value.repeatMode)
        assertTrue(controller.playbackState.value.isPlaying)
    }

    @Test
    fun `skipToPrevious restarts song when position is above 3s and goes previous when at or below 3s`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val fakePlayer = FakeQueuePlayer()
        val connector = FakeConnector(fakePlayer)
        val controller = MediaControllerPlayerController(
            connector = connector,
            mainDispatcher = dispatcher,
            random = Random(42),
            positionPollIntervalMs = 250L,
            externalScope = backgroundScope,
        )

        controller.playSongs(listOf(song(1), song(2), song(3)), startIndex = 2, shuffle = false)
        runCurrent()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        // Position > 3s -> restarts current song (index stays 2, position becomes 0)
        fakePlayer.positionMs = 5_500L
        controller.skipToPrevious()
        runCurrent()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertEquals(2, controller.playbackState.value.currentIndex)
        assertEquals(0L, fakePlayer.positionMs)

        // Position <= 3s -> goes to previous song (index 1)
        fakePlayer.positionMs = 2_500L
        controller.skipToPrevious()
        runCurrent()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertEquals(1, controller.playbackState.value.currentIndex)
        assertEquals(2L, controller.playbackState.value.currentSong?.id)
    }

    @Test
    fun `shuffle exposes queue in play order and disabling shuffle restores original order keeping current song`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val fakePlayer = FakeQueuePlayer()
        val connector = FakeConnector(fakePlayer)
        val controller = MediaControllerPlayerController(
            connector = connector,
            mainDispatcher = dispatcher,
            random = Random(7),
            positionPollIntervalMs = 250L,
            externalScope = backgroundScope,
        )

        val songs = listOf(song(10), song(20), song(30), song(40))
        controller.playSongs(songs, startIndex = 0, shuffle = true)
        runCurrent()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertTrue(controller.playbackState.value.shuffleEnabled)
        assertEquals(4, controller.queue.value.size)
        val shuffledIds = controller.queue.value.map { it.song.id }
        assertEquals(setOf(10L, 20L, 30L, 40L), shuffledIds.toSet())
        // Current index in queue is 0 and points to the playing song (CA-R.3)
        assertEquals(0, controller.playbackState.value.currentIndex)
        val currentPlayingId = controller.playbackState.value.currentSong?.id

        // Move item in shuffled queue -> sends custom command & updates play order
        val movedId = controller.queue.value[3].song.id
        controller.moveQueueItem(3, 1)
        runCurrent()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(movedId, controller.queue.value[1].song.id)
        assertEquals(currentPlayingId, controller.playbackState.value.currentSong?.id)

        // Disable shuffle -> returns to original order while keeping current song (CA-R.2)
        controller.setShuffleEnabled(false)
        runCurrent()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertFalse(controller.playbackState.value.shuffleEnabled)
        assertEquals(listOf(10L, 20L, 30L, 40L), controller.queue.value.map { it.song.id })
        assertEquals(currentPlayingId, controller.playbackState.value.currentSong?.id)
        assertEquals(
            listOf(10L, 20L, 30L, 40L).indexOf(currentPlayingId),
            controller.playbackState.value.currentIndex,
        )
    }

    @Test
    fun `removeQueueItem on current item advances and emptying queue clears state`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val fakePlayer = FakeQueuePlayer()
        val connector = FakeConnector(fakePlayer)
        val controller = MediaControllerPlayerController(
            connector = connector,
            mainDispatcher = dispatcher,
            random = Random(1),
            positionPollIntervalMs = 250L,
            externalScope = backgroundScope,
        )

        controller.playSongs(listOf(song(1), song(2)), startIndex = 0, shuffle = false)
        runCurrent()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        controller.removeQueueItem(0)
        runCurrent()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertEquals(listOf(2L), controller.queue.value.map { it.song.id })
        assertEquals(0, controller.playbackState.value.currentIndex)
        assertEquals(2L, controller.playbackState.value.currentSong?.id)

        controller.removeQueueItem(0)
        runCurrent()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertTrue(controller.queue.value.isEmpty())
        assertNull(controller.playbackState.value.currentSong)
        assertFalse(controller.playbackState.value.isPlaying)
    }

    @Test
    fun `positionMs polls while playing and stops polling when paused`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val fakePlayer = FakeQueuePlayer()
        val connector = FakeConnector(fakePlayer)
        val controller = MediaControllerPlayerController(
            connector = connector,
            mainDispatcher = dispatcher,
            random = Random(1),
            positionPollIntervalMs = 250L,
            externalScope = backgroundScope,
        )

        controller.playSongs(listOf(song(1)), startIndex = 0, shuffle = false)
        runCurrent()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertTrue(controller.playbackState.value.isPlaying)
        fakePlayer.positionMs = 1_200L
        advanceTimeBy(300L)
        runCurrent()
        assertEquals(1_200L, controller.playbackState.value.positionMs)

        controller.pause()
        runCurrent()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertFalse(controller.playbackState.value.isPlaying)

        // Advance time while paused: position polling should NOT keep firing
        fakePlayer.positionMs = 9_999L
        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(1_200L, controller.playbackState.value.positionMs)
    }

    @Test
    fun `one togglePlayPause at the end of the queue restarts from the head of the play order`() =
        assertRestartsFromQueueHead { togglePlayPause() }

    @Test
    fun `play at the end of the queue restarts from the head of the play order`() =
        assertRestartsFromQueueHead { play() }

    @Test
    fun `one togglePlayPause retries after playback stopped on errors`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val fakePlayer = FakeQueuePlayer()
        val controller = MediaControllerPlayerController(
            connector = FakeConnector(fakePlayer),
            mainDispatcher = dispatcher,
            random = Random(1),
            positionPollIntervalMs = 250L,
            externalScope = backgroundScope,
        )
        controller.playSongs(listOf(song(1), song(2)))
        runCurrent()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        fakePlayer.stopAfterErrors()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertFalse(controller.playbackState.value.isPlaying)

        controller.togglePlayPause()
        runCurrent()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertTrue(controller.playbackState.value.isPlaying)
    }

    private fun assertRestartsFromQueueHead(command: MediaControllerPlayerController.() -> Unit) = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val fakePlayer = FakeQueuePlayer()
        val controller = MediaControllerPlayerController(
            connector = FakeConnector(fakePlayer),
            mainDispatcher = dispatcher,
            random = Random(7),
            positionPollIntervalMs = 250L,
            externalScope = backgroundScope,
        )
        val songs = listOf(song(10), song(20), song(30), song(40))
        controller.playSongs(songs, shuffle = true)
        runCurrent()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val head = controller.queue.value.first().song.id
        assertNotEquals("the head must differ from timeline index 0", 10L, head)

        fakePlayer.finishQueue()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(3, controller.playbackState.value.currentIndex)
        assertFalse(controller.playbackState.value.isPlaying)

        controller.command()
        runCurrent()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertTrue(controller.playbackState.value.isPlaying)
        assertEquals(0, controller.playbackState.value.currentIndex)
        assertEquals(head, controller.playbackState.value.currentSong?.id)
    }

    private class FakeQueuePlayer : SimpleBasePlayer(Looper.getMainLooper()) {
        private val items = mutableListOf<MediaItem>()
        private var currentIndex = 0
        private var shuffleEnabled = false
        private var repeatModeVal = REPEAT_MODE_OFF
        private var playWhenReadyFlag = false
        private var playbackStateVal = STATE_IDLE
        private var shuffleOrder = TicTuneShuffleOrder.create(0)
        var positionMs = 0L

        fun moveShuffledPlayOrder(fromPlayIndex: Int, toPlayIndex: Int) {
            shuffleOrder = shuffleOrder.moveInPlayOrder(fromPlayIndex, toPlayIndex)
            invalidateState()
        }

        /** What the engine leaves when every track fails: stopped, still "play when ready". */
        fun stopAfterErrors() {
            playbackStateVal = STATE_IDLE
            invalidateState()
        }

        /** What ExoPlayer reports after the last track with repeat off: ended, still "play when ready". */
        fun finishQueue() {
            currentIndex = if (shuffleEnabled) shuffleOrder.lastIndex else items.lastIndex
            playbackStateVal = STATE_ENDED
            invalidateState()
        }

        override fun getState(): State {
            val validIndex = if (items.isEmpty()) C.INDEX_UNSET else currentIndex.coerceIn(0, items.lastIndex)
            val timeline = ShuffledListTimeline(items.toList(), shuffleOrder)
            return State.Builder()
                .setAvailableCommands(
                    Player.Commands.Builder().addAll(
                        COMMAND_PLAY_PAUSE,
                        COMMAND_PREPARE,
                        COMMAND_STOP,
                        COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                        COMMAND_SEEK_TO_MEDIA_ITEM,
                        COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                        COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                        COMMAND_SET_SHUFFLE_MODE,
                        COMMAND_SET_REPEAT_MODE,
                        COMMAND_SET_MEDIA_ITEM,
                        COMMAND_CHANGE_MEDIA_ITEMS,
                    ).build(),
                )
                .setPlaylist(timeline, Tracks.EMPTY, MediaMetadata.EMPTY)
                .setShuffleModeEnabled(shuffleEnabled)
                .setRepeatMode(repeatModeVal)
                .setCurrentMediaItemIndex(validIndex)
                .setContentPositionMs { positionMs }
                .setPlayWhenReady(playWhenReadyFlag, PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                .setPlaybackState(playbackStateVal)
                .build()
        }

        override fun handleSetMediaItems(
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<*> {
            items.clear()
            items.addAll(mediaItems)
            currentIndex = if (items.isEmpty()) 0 else startIndex.coerceIn(0, items.lastIndex)
            positionMs = startPositionMs.coerceAtLeast(0L)
            shuffleOrder = TicTuneShuffleOrder.create(items.size, startTimelineIndex = currentIndex, random = Random(11))
            invalidateState()
            return Futures.immediateVoidFuture()
        }

        override fun handleSetShuffleModeEnabled(shuffleModeEnabled: Boolean): ListenableFuture<*> {
            if (shuffleModeEnabled && !this.shuffleEnabled) {
                shuffleOrder = TicTuneShuffleOrder.create(
                    items.size,
                    startTimelineIndex = currentIndex.takeIf { it in items.indices } ?: C.INDEX_UNSET,
                    random = Random(11),
                )
            }
            this.shuffleEnabled = shuffleModeEnabled
            invalidateState()
            return Futures.immediateVoidFuture()
        }

        override fun handleSetRepeatMode(repeatMode: Int): ListenableFuture<*> {
            repeatModeVal = repeatMode
            invalidateState()
            return Futures.immediateVoidFuture()
        }

        override fun handlePrepare(): ListenableFuture<*> {
            playbackStateVal = if (items.isEmpty()) STATE_IDLE else STATE_READY
            invalidateState()
            return Futures.immediateVoidFuture()
        }

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
            playWhenReadyFlag = playWhenReady
            if (playWhenReady && items.isNotEmpty() && playbackStateVal != STATE_ENDED) {
                playbackStateVal = STATE_READY
            }
            invalidateState()
            return Futures.immediateVoidFuture()
        }

        override fun handleStop(): ListenableFuture<*> {
            playWhenReadyFlag = false
            playbackStateVal = STATE_IDLE
            invalidateState()
            return Futures.immediateVoidFuture()
        }

        override fun handleSeek(
            mediaItemIndex: Int,
            positionMs: Long,
            seekCommand: Int,
        ): ListenableFuture<*> {
            if (mediaItemIndex != C.INDEX_UNSET && mediaItemIndex in items.indices) {
                currentIndex = mediaItemIndex
            }
            this.positionMs = positionMs.coerceAtLeast(0L)
            if (playbackStateVal == STATE_ENDED) {
                playbackStateVal = STATE_READY
            }
            invalidateState()
            return Futures.immediateVoidFuture()
        }

        override fun handleMoveMediaItems(
            fromIndex: Int,
            toIndex: Int,
            newIndex: Int,
        ): ListenableFuture<*> {
            val moved = items.removeAt(fromIndex)
            val target = newIndex.coerceIn(0, items.size)
            items.add(target, moved)
            invalidateState()
            return Futures.immediateVoidFuture()
        }

        override fun handleRemoveMediaItems(fromIndex: Int, toIndex: Int): ListenableFuture<*> {
            for (i in (toIndex - 1) downTo fromIndex) {
                if (i in items.indices) items.removeAt(i)
            }
            if (items.isEmpty()) {
                currentIndex = 0
                playWhenReadyFlag = false
                playbackStateVal = STATE_IDLE
            } else {
                currentIndex = currentIndex.coerceIn(0, items.lastIndex)
            }
            shuffleOrder = shuffleOrder.cloneAndRemove(fromIndex, toIndex) as TicTuneShuffleOrder
            invalidateState()
            return Futures.immediateVoidFuture()
        }
    }

    private class ShuffledListTimeline(
        private val items: List<MediaItem>,
        private val shuffleOrder: TicTuneShuffleOrder,
    ) : Timeline() {
        override fun getWindowCount(): Int = items.size
        override fun getPeriodCount(): Int = items.size

        override fun getFirstWindowIndex(shuffleModeEnabled: Boolean): Int {
            if (items.isEmpty()) return C.INDEX_UNSET
            return if (shuffleModeEnabled) shuffleOrder.firstIndex else 0
        }

        override fun getLastWindowIndex(shuffleModeEnabled: Boolean): Int {
            if (items.isEmpty()) return C.INDEX_UNSET
            return if (shuffleModeEnabled) shuffleOrder.lastIndex else items.lastIndex
        }

        override fun getNextWindowIndex(
            windowIndex: Int,
            repeatMode: Int,
            shuffleModeEnabled: Boolean,
        ): Int {
            if (repeatMode == Player.REPEAT_MODE_ONE) return windowIndex
            val next = if (shuffleModeEnabled) {
                shuffleOrder.getNextIndex(windowIndex)
            } else {
                if (windowIndex + 1 < items.size) windowIndex + 1 else C.INDEX_UNSET
            }
            if (next != C.INDEX_UNSET) return next
            return if (repeatMode == Player.REPEAT_MODE_ALL) {
                getFirstWindowIndex(shuffleModeEnabled)
            } else {
                C.INDEX_UNSET
            }
        }

        override fun getPreviousWindowIndex(
            windowIndex: Int,
            repeatMode: Int,
            shuffleModeEnabled: Boolean,
        ): Int {
            if (repeatMode == Player.REPEAT_MODE_ONE) return windowIndex
            val prev = if (shuffleModeEnabled) {
                shuffleOrder.getPreviousIndex(windowIndex)
            } else {
                if (windowIndex > 0) windowIndex - 1 else C.INDEX_UNSET
            }
            if (prev != C.INDEX_UNSET) return prev
            return if (repeatMode == Player.REPEAT_MODE_ALL) {
                getLastWindowIndex(shuffleModeEnabled)
            } else {
                C.INDEX_UNSET
            }
        }

        override fun getWindow(windowIndex: Int, window: Window, defaultPositionProjectionUs: Long): Window =
            window.set(
                windowIndex,
                items[windowIndex],
                null,
                0L,
                0L,
                0L,
                true,
                false,
                null,
                0L,
                200_000_000L,
                windowIndex,
                windowIndex,
                0L,
            )

        override fun getPeriod(periodIndex: Int, period: Period, setIds: Boolean): Period =
            period.set(periodIndex, periodIndex, 0, 200_000_000L, 0L, androidx.media3.common.AdPlaybackState.NONE, false)

        override fun getIndexOfPeriod(uid: Any): Int = uid as? Int ?: C.INDEX_UNSET
        override fun getUidOfPeriod(periodIndex: Int): Any = periodIndex
    }
}
