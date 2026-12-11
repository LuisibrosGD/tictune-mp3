package app.tictune.player

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import app.tictune.core.contract.PlayerController
import app.tictune.core.model.PlaybackState
import app.tictune.core.model.QueueEntry
import app.tictune.core.model.QueueSource
import app.tictune.core.model.RepeatMode
import app.tictune.core.model.Song
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.Executor
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Pure mapper converting Media3 player properties and [Timeline] into domain [QueueEntry] list
 * (always in play order) and [PlaybackState].
 */
object PlayerStateMapper {

    fun map(
        timeline: Timeline,
        currentMediaItemIndex: Int,
        isPlaying: Boolean,
        playbackState: Int,
        positionMs: Long,
        durationMs: Long,
        shuffleEnabled: Boolean,
        repeatMode: RepeatMode,
        hasNext: Boolean,
        hasPrevious: Boolean,
    ): Pair<List<QueueEntry>, PlaybackState> {
        val playOrder = QueueOrder.buildPlayOrder(timeline, shuffleEnabled)
        if (playOrder.isEmpty()) {
            return emptyList<QueueEntry>() to PlaybackState(
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
            )
        }

        val window = Timeline.Window()
        val entries = ArrayList<QueueEntry>(playOrder.size)
        for (timelineIndex in playOrder) {
            val mediaItem = timeline.getWindow(timelineIndex, window).mediaItem
            val entry = MediaItemMapper.toQueueEntry(mediaItem) ?: fallbackQueueEntry(mediaItem, timelineIndex)
            entries.add(entry)
        }

        val currentPlayIndex = QueueOrder.timelineIndexToPlayIndex(playOrder, currentMediaItemIndex) ?: -1
        val currentEntry = entries.getOrNull(currentPlayIndex)
        val resolvedDuration = when {
            durationMs != C.TIME_UNSET && durationMs > 0L -> durationMs
            currentEntry != null -> currentEntry.song.durationMs.coerceAtLeast(0L)
            else -> 0L
        }
        val resolvedPosition = if (currentEntry != null) {
            positionMs.coerceAtLeast(0L)
        } else {
            0L
        }

        val state = PlaybackState(
            currentSong = currentEntry?.song,
            isPlaying = currentEntry != null && isPlaying,
            isBuffering = currentEntry != null && playbackState == Player.STATE_BUFFERING,
            positionMs = resolvedPosition,
            durationMs = resolvedDuration,
            currentIndex = currentPlayIndex,
            shuffleEnabled = shuffleEnabled,
            repeatMode = repeatMode,
            hasNext = hasNext,
            hasPrevious = hasPrevious,
            source = currentEntry?.let {
                MediaItemMapper.toSource(timeline.getWindow(currentMediaItemIndex, window).mediaItem)
            },
        )
        return entries to state
    }

    private fun fallbackQueueEntry(mediaItem: MediaItem, timelineIndex: Int): QueueEntry {
        val metadata = mediaItem.mediaMetadata
        val song = Song(
            id = mediaItem.mediaId.toLongOrNull() ?: timelineIndex.toLong(),
            title = metadata.title?.toString().orEmpty(),
            artist = metadata.artist?.toString().orEmpty(),
            artistId = 0L,
            album = metadata.albumTitle?.toString().orEmpty(),
            albumId = 0L,
            durationMs = metadata.durationMs ?: 0L,
            uri = mediaItem.requestMetadata.mediaUri?.toString()
                ?: mediaItem.localConfiguration?.uri?.toString()
                .orEmpty(),
            artworkUri = metadata.artworkUri?.toString(),
            trackNumber = metadata.trackNumber,
            dateAddedEpochSec = 0L,
            folder = "",
        )
        return QueueEntry(
            entryId = "fallback-$timelineIndex-${mediaItem.mediaId}",
            song = song,
        )
    }
}

interface MediaControllerConnector {
    /** Connects unless there is already a connection or an attempt in progress. */
    fun connectAsync(onConnected: (Player) -> Unit, onDisconnected: () -> Unit)
    fun sendCustomCommand(player: Player, action: String, args: Bundle)
}

internal class ServiceMediaControllerConnector(
    private val context: Context,
    private val sessionToken: () -> SessionToken = {
        SessionToken(context, ComponentName(context, PlaybackService::class.java))
    },
) : MediaControllerConnector {

    private val mainExecutor: Executor = ContextCompat.getMainExecutor(context)
    private var controllerFuture: ListenableFuture<MediaController>? = null

    override fun connectAsync(onConnected: (Player) -> Unit, onDisconnected: () -> Unit) {
        if (controllerFuture != null) return
        val future = MediaController.Builder(context, sessionToken())
            .setListener(
                object : MediaController.Listener {
                    override fun onDisconnected(controller: MediaController) {
                        controllerFuture = null
                        onDisconnected()
                    }
                },
            )
            .buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }
                    .onSuccess { controller -> onConnected(controller) }
                    .onFailure { controllerFuture = null }
            },
            mainExecutor,
        )
    }

    override fun sendCustomCommand(player: Player, action: String, args: Bundle) {
        if (player is MediaController) {
            player.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), args)
        }
    }
}

/**
 * [PlayerController] backed by Media3 [MediaController] connected asynchronously to [PlaybackService].
 * Commands issued before connection completes are queued in FIFO order and executed once connected.
 */
@Singleton
class MediaControllerPlayerController internal constructor(
    private val connector: MediaControllerConnector,
    mainDispatcher: CoroutineDispatcher,
    private val random: Random,
    private val positionPollIntervalMs: Long = DEFAULT_POSITION_POLL_INTERVAL_MS,
    private val externalScope: CoroutineScope? = null,
) : PlayerController {

    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : this(
        connector = ServiceMediaControllerConnector(context),
        mainDispatcher = Dispatchers.Main.immediate,
        random = Random.Default,
    )

    private val scope: CoroutineScope = externalScope ?: CoroutineScope(SupervisorJob() + mainDispatcher)
    private val pendingActions = ArrayDeque<(Player) -> Unit>()
    private var activePlayer: Player? = null
    private var currentPlayOrder: List<Int> = emptyList()
    private var positionPollingJob: Job? = null

    private val _playbackState = MutableStateFlow(PlaybackState())
    override val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _queue = MutableStateFlow<List<QueueEntry>>(emptyList())
    override val queue: StateFlow<List<QueueEntry>> = _queue.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncFromPlayer(player)
        }
    }

    init {
        ensureConnected()
    }

    override fun playSongs(
        songs: List<Song>,
        startIndex: Int,
        shuffle: Boolean,
        keepShuffle: Boolean,
        source: QueueSource?,
    ) {
        withController { player ->
            if (songs.isEmpty()) {
                player.clearMediaItems()
                player.stop()
                syncFromPlayer(player)
                return@withController
            }
            val mediaItems = songs.map { MediaItemMapper.toMediaItem(it, source = source) }
            val shuffleMode = if (keepShuffle) player.shuffleModeEnabled else shuffle
            val resolvedStart = if (shuffle && !keepShuffle) {
                random.nextInt(mediaItems.size)
            } else {
                startIndex.coerceIn(0, mediaItems.lastIndex)
            }

            player.setMediaItems(mediaItems, resolvedStart, 0L)
            player.shuffleModeEnabled = shuffleMode
            player.prepare()
            player.play()
        }
    }

    override fun restoreQueue(
        songs: List<Song>,
        startIndex: Int,
        positionMs: Long,
        shuffle: Boolean,
        repeatMode: RepeatMode,
        source: QueueSource?,
    ) {
        withController { player ->
            // La música que ya suena, o lo que el usuario acaba de elegir, manda sobre lo guardado.
            if (songs.isEmpty() || player.mediaItemCount > 0) return@withController
            val mediaItems = songs.map { MediaItemMapper.toMediaItem(it, source = source) }
            // Sin prepare(): queda en pausa y sin notificación hasta que se pulse reproducir.
            player.setMediaItems(mediaItems, startIndex.coerceIn(0, mediaItems.lastIndex), positionMs.coerceAtLeast(0L))
            player.shuffleModeEnabled = shuffle
            player.repeatMode = repeatMode.toMedia3RepeatMode()
        }
    }

    override fun play() {
        withController(::startPlayback)
    }

    override fun pause() {
        withController { player ->
            player.pause()
        }
    }

    override fun togglePlayPause() {
        withController { player ->
            // playWhenReady stays true after the queue ends or errors stop it, with nothing playing.
            val stopped = player.playbackState == Player.STATE_ENDED || player.playbackState == Player.STATE_IDLE
            if (player.playWhenReady && !stopped) {
                player.pause()
            } else {
                startPlayback(player)
            }
        }
    }

    override fun skipToNext() {
        withController { player ->
            if (player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                if (player.playbackState == Player.STATE_IDLE) {
                    player.prepare()
                }
                player.play()
            }
        }
    }

    override fun skipToPrevious() {
        withController { player ->
            if (player.currentPosition > PlaybackEngine.PREVIOUS_THRESHOLD_MS) {
                player.seekTo(0L)
            } else if (player.hasPreviousMediaItem()) {
                player.seekToPreviousMediaItem()
                if (player.playbackState == Player.STATE_IDLE) {
                    player.prepare()
                }
                player.play()
            } else {
                player.seekTo(0L)
            }
        }
    }

    override fun seekTo(positionMs: Long) {
        withController { player ->
            val clamped = positionMs.coerceAtLeast(0L)
            player.seekTo(clamped)
            _playbackState.update { it.copy(positionMs = clamped) }
        }
    }

    override fun skipToQueueIndex(index: Int) {
        withController { player ->
            val timelineIndex = QueueOrder.playIndexToTimelineIndex(currentPlayOrder, index) ?: return@withController
            player.seekTo(timelineIndex, 0L)
            if (player.playbackState == Player.STATE_IDLE) {
                player.prepare()
            }
            player.play()
        }
    }

    override fun setShuffleEnabled(enabled: Boolean) {
        withController { player ->
            player.shuffleModeEnabled = enabled
        }
    }

    override fun setRepeatMode(mode: RepeatMode) {
        withController { player ->
            player.repeatMode = mode.toMedia3RepeatMode()
        }
    }

    override fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        withController { player ->
            val queueSize = currentPlayOrder.size
            if (fromIndex !in 0 until queueSize || toIndex !in 0 until queueSize || fromIndex == toIndex) {
                return@withController
            }
            if (!player.shuffleModeEnabled) {
                player.moveMediaItem(fromIndex, toIndex)
            } else {
                connector.sendCustomCommand(
                    player,
                    PlaybackEngine.ACTION_MOVE_PLAY_ORDER,
                    Bundle().apply {
                        putInt(PlaybackEngine.EXTRA_FROM_INDEX, fromIndex)
                        putInt(PlaybackEngine.EXTRA_TO_INDEX, toIndex)
                    },
                )
            }
        }
    }

    override fun removeQueueItem(index: Int) {
        withController { player ->
            val timelineIndex = QueueOrder.playIndexToTimelineIndex(currentPlayOrder, index) ?: return@withController
            player.removeMediaItem(timelineIndex)
        }
    }

    private fun ensureConnected() {
        connector.connectAsync(
            onConnected = { player ->
                activePlayer = player
                player.addListener(playerListener)
                while (pendingActions.isNotEmpty()) {
                    pendingActions.removeFirst().invoke(player)
                }
                syncFromPlayer(player)
            },
            onDisconnected = ::onDisconnected,
        )
    }

    /** The session is gone and its queue with it: drop the dead player so the next command reconnects. */
    private fun onDisconnected() {
        activePlayer?.removeListener(playerListener)
        activePlayer = null
        positionPollingJob?.cancel()
        positionPollingJob = null
        currentPlayOrder = emptyList()
        _queue.value = emptyList()
        _playbackState.value = PlaybackState()
    }

    /** Starts or resumes; an ended queue starts over from the head of the play order. */
    private fun startPlayback(player: Player) {
        if (player.mediaItemCount == 0) return
        if (player.playbackState == Player.STATE_IDLE) {
            player.prepare()
        } else if (player.playbackState == Player.STATE_ENDED) {
            val head = player.currentTimeline.getFirstWindowIndex(player.shuffleModeEnabled)
            player.seekTo(head, 0L)
        }
        player.play()
    }

    private fun withController(action: (Player) -> Unit) {
        scope.launch {
            val player = activePlayer
            if (player != null) {
                action(player)
            } else {
                pendingActions.addLast(action)
                ensureConnected()
            }
        }
    }

    private fun syncFromPlayer(player: Player) {
        val timeline = player.currentTimeline
        val shuffleEnabled = player.shuffleModeEnabled
        currentPlayOrder = QueueOrder.buildPlayOrder(timeline, shuffleEnabled)

        val (entries, state) = PlayerStateMapper.map(
            timeline = timeline,
            currentMediaItemIndex = player.currentMediaItemIndex,
            isPlaying = player.isPlaying,
            playbackState = player.playbackState,
            positionMs = player.currentPosition,
            durationMs = player.duration,
            shuffleEnabled = shuffleEnabled,
            repeatMode = player.repeatMode.toDomainRepeatMode(),
            hasNext = player.hasNextMediaItem(),
            hasPrevious = player.hasPreviousMediaItem(),
        )

        _queue.value = entries
        _playbackState.value = state
        updatePositionPolling(player, state.isPlaying)
    }

    private fun updatePositionPolling(player: Player, isPlaying: Boolean) {
        if (!isPlaying) {
            positionPollingJob?.cancel()
            positionPollingJob = null
            return
        }
        if (positionPollingJob?.isActive == true) return
        positionPollingJob = scope.launch {
            while (isActive && activePlayer === player && player.isPlaying) {
                delay(positionPollIntervalMs)
                if (activePlayer === player && player.isPlaying) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    _playbackState.update { it.copy(positionMs = pos) }
                }
            }
        }
    }

    companion object {
        const val DEFAULT_POSITION_POLL_INTERVAL_MS = 250L
    }
}

private fun RepeatMode.toMedia3RepeatMode(): Int = when (this) {
    RepeatMode.OFF -> Player.REPEAT_MODE_OFF
    RepeatMode.ALL -> Player.REPEAT_MODE_ALL
    RepeatMode.ONE -> Player.REPEAT_MODE_ONE
}

private fun Int.toDomainRepeatMode(): RepeatMode = when (this) {
    Player.REPEAT_MODE_ALL -> RepeatMode.ALL
    Player.REPEAT_MODE_ONE -> RepeatMode.ONE
    else -> RepeatMode.OFF
}
