package app.tictune.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import app.tictune.MainActivity
import app.tictune.R
import app.tictune.core.contract.PlaybackStatusSource
import app.tictune.core.contract.SettingsRepository
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface PlaybackNoticeReporter {
    fun showTrackSkippedNotice(songTitle: String?)
}

private class ToastPlaybackNoticeReporter(
    private val context: Context,
) : PlaybackNoticeReporter {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun showTrackSkippedNotice(songTitle: String?) {
        val message = if (songTitle.isNullOrBlank()) {
            context.getString(R.string.player_track_error_skipped_unknown)
        } else {
            context.getString(R.string.player_track_error_skipped, songTitle)
        }
        val showToast = Runnable {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            showToast.run()
        } else {
            mainHandler.post(showToast)
        }
    }
}

/**
 * Process-wide owner of the ExoPlayer instance, audio focus, shuffle order and MediaSession.
 * Exposes [PlaybackStatusSource.isPlaying] directly in-process for TimeAnnouncer.
 */
@Singleton
@OptIn(UnstableApi::class)
class PlaybackEngine internal constructor(
    private val context: Context,
    audioFocusGateway: AudioFocusGateway,
    settingsRepository: SettingsRepository,
    private val noticeReporter: PlaybackNoticeReporter,
    mainDispatcher: CoroutineDispatcher,
    private val random: Random,
) : PlaybackStatusSource {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        audioFocusGateway: AudioFocusGateway,
        settingsRepository: SettingsRepository,
    ) : this(
        context = context,
        audioFocusGateway = audioFocusGateway,
        settingsRepository = settingsRepository,
        noticeReporter = ToastPlaybackNoticeReporter(context),
        mainDispatcher = Dispatchers.Main.immediate,
        random = Random.Default,
    )

    private val engineScope = CoroutineScope(SupervisorJob() + mainDispatcher)

    internal val audioFocusController = AudioFocusController(
        audioFocusGateway = audioFocusGateway,
        settingsRepository = settingsRepository,
        scope = engineScope,
    )

    private val _isPlaying = MutableStateFlow(false)
    override val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private var exoPlayer: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var consecutiveErrors: Int = 0

    fun acquireSession(contextForActivity: Context): MediaSession {
        mediaSession?.let { return it }

        val player = createExoPlayer()
        val wrapper = FocusAndShuffleForwardingPlayer(player)
        val launchIntent = Intent(contextForActivity, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_PLAYER, true)
        }
        val sessionActivity = PendingIntent.getActivity(
            contextForActivity,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val session = MediaSession.Builder(contextForActivity, wrapper)
            .setSessionActivity(sessionActivity)
            .setCallback(SessionCallback(player))
            .build()

        exoPlayer = player
        mediaSession = session
        return session
    }

    fun releaseSession() {
        mediaSession?.release()
        mediaSession = null
        audioFocusController.detachTarget()
        audioFocusController.abandonFocus()
        exoPlayer?.release()
        exoPlayer = null
        consecutiveErrors = 0
        _isPlaying.value = false
    }

    private fun createExoPlayer(): ExoPlayer {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(context)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ false)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setMaxSeekToPreviousPositionMs(PREVIOUS_THRESHOLD_MS)
            .build()

        audioFocusController.attachTarget(
            object : AudioFocusTarget {
                override fun isActivelyPlaying(): Boolean = player.isPlaying || player.playWhenReady

                override fun pauseFromFocus() {
                    player.pause()
                }

                override fun resumeFromFocus() {
                    if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) {
                        player.prepare()
                    }
                    player.play()
                }

                override fun setDuckGain(gain: Float) {
                    player.volume = gain
                }
            },
        )

        player.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _isPlaying.value = isPlaying
                    if (isPlaying) {
                        consecutiveErrors = 0
                    }
                }

                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    if (playWhenReady && !audioFocusController.hasFocus) {
                        if (!audioFocusController.requestFocus()) {
                            player.pause()
                        }
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        consecutiveErrors = 0
                    } else if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
                        if (!player.isPlaying) {
                            _isPlaying.value = false
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    handlePlayerError(player)
                }
            },
        )

        return player
    }

    internal fun handlePlayerError(player: Player) {
        val failedTitle = player.currentMediaItem?.mediaMetadata?.title?.toString()
        noticeReporter.showTrackSkippedNotice(failedTitle)

        val itemCount = player.mediaItemCount
        if (itemCount <= 0) {
            _isPlaying.value = false
            return
        }

        consecutiveErrors++
        val timeline = player.currentTimeline
        val currentIdx = player.currentMediaItemIndex
        val effectiveRepeat = if (player.repeatMode == Player.REPEAT_MODE_ONE) {
            Player.REPEAT_MODE_OFF
        } else {
            player.repeatMode
        }
        val nextIndex = if (!timeline.isEmpty && currentIdx in 0 until timeline.windowCount) {
            timeline.getNextWindowIndex(currentIdx, effectiveRepeat, player.shuffleModeEnabled)
        } else {
            C.INDEX_UNSET
        }

        if (nextIndex != C.INDEX_UNSET && consecutiveErrors < itemCount) {
            val shouldResume = player.playWhenReady || audioFocusController.hasFocus
            player.seekTo(nextIndex, 0L)
            player.prepare()
            if (shouldResume && audioFocusController.requestFocus()) {
                player.play()
            }
        } else {
            consecutiveErrors = 0
            player.stop()
            _isPlaying.value = false
        }
    }

    private fun applyFreshShuffleOrder(player: ExoPlayer, startTimelineIndex: Int) {
        val count = player.mediaItemCount
        val resolvedStart = if (startTimelineIndex in 0 until count) startTimelineIndex else C.INDEX_UNSET
        player.setShuffleOrder(TicTuneShuffleOrder.create(count, resolvedStart, random))
    }

    /**
     * Reorders the order the player holds right now: ExoPlayer replaces it with a clone on every
     * playlist change, so a copy kept here would go stale.
     */
    private fun moveInShuffledPlayOrder(player: ExoPlayer, fromPlayIndex: Int, toPlayIndex: Int) {
        val current = player.shuffleOrder as? TicTuneShuffleOrder
            ?: TicTuneShuffleOrder(
                QueueOrder.buildPlayOrder(player.currentTimeline, true).toIntArray(),
                random,
            )
        player.setShuffleOrder(current.moveInPlayOrder(fromPlayIndex, toPlayIndex))
    }

    private inner class FocusAndShuffleForwardingPlayer(
        private val exo: ExoPlayer,
    ) : ForwardingPlayer(exo) {

        override fun play() {
            if (audioFocusController.requestFocus()) {
                super.play()
            }
        }

        override fun setPlayWhenReady(playWhenReady: Boolean) {
            if (playWhenReady) {
                if (audioFocusController.requestFocus()) {
                    super.setPlayWhenReady(true)
                }
            } else {
                audioFocusController.onUserPause()
                super.setPlayWhenReady(false)
            }
        }

        override fun pause() {
            audioFocusController.onUserPause()
            super.pause()
        }

        override fun stop() {
            audioFocusController.abandonFocus()
            super.stop()
        }

        override fun seekToPrevious() {
            if (super.getCurrentPosition() > PREVIOUS_THRESHOLD_MS) {
                super.seekTo(0L)
            } else {
                super.seekToPrevious()
            }
        }

        override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) {
            if (shuffleModeEnabled && !super.getShuffleModeEnabled()) {
                applyFreshShuffleOrder(exo, super.getCurrentMediaItemIndex())
            }
            super.setShuffleModeEnabled(shuffleModeEnabled)
        }

        override fun setMediaItems(
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ) {
            super.setMediaItems(mediaItems, startIndex, startPositionMs)
            if (super.getShuffleModeEnabled()) {
                applyFreshShuffleOrder(exo, startIndex)
            }
        }

        override fun setMediaItems(mediaItems: MutableList<MediaItem>, resetPosition: Boolean) {
            super.setMediaItems(mediaItems, resetPosition)
            if (super.getShuffleModeEnabled()) {
                val startIdx = if (resetPosition) 0 else super.getCurrentMediaItemIndex()
                applyFreshShuffleOrder(exo, startIdx)
            }
        }
    }

    private inner class SessionCallback(
        private val exo: ExoPlayer,
    ) : MediaSession.Callback {

        override fun onConnectAsync(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.ConnectionResult> {
            val result = MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
            if (controller.isTrusted) {
                result.setAvailableSessionCommands(
                    MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                        .add(SessionCommand(ACTION_RESHUFFLE, Bundle.EMPTY))
                        .add(SessionCommand(ACTION_MOVE_PLAY_ORDER, Bundle.EMPTY))
                        .build(),
                )
            }
            return Futures.immediateFuture(result.build())
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> =
            Futures.immediateFuture(mediaItems.map(MediaItemMapper::resolvePlayableMediaItem).toMutableList())

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            return when (customCommand.customAction) {
                ACTION_RESHUFFLE -> {
                    val requestedStart = args.getInt(EXTRA_START_INDEX, exo.currentMediaItemIndex)
                    applyFreshShuffleOrder(exo, requestedStart)
                    if (!exo.shuffleModeEnabled) {
                        exo.shuffleModeEnabled = true
                    }
                    Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                ACTION_MOVE_PLAY_ORDER -> {
                    val fromPlayIndex = args.getInt(EXTRA_FROM_INDEX, -1)
                    val toPlayIndex = args.getInt(EXTRA_TO_INDEX, -1)
                    if (exo.shuffleModeEnabled) {
                        moveInShuffledPlayOrder(exo, fromPlayIndex, toPlayIndex)
                    }
                    Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                else -> super.onCustomCommand(session, controller, customCommand, args)
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_PLAYER = "open_player"
        const val PREVIOUS_THRESHOLD_MS = 3_000L
        const val ACTION_RESHUFFLE = "app.tictune.player.action.RESHUFFLE"
        const val ACTION_MOVE_PLAY_ORDER = "app.tictune.player.action.MOVE_PLAY_ORDER"
        const val EXTRA_START_INDEX = "start_index"
        const val EXTRA_FROM_INDEX = "from_index"
        const val EXTRA_TO_INDEX = "to_index"
    }
}
