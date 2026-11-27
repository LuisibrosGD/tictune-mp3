package app.tictune.player

import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import app.tictune.R
import app.tictune.core.contract.TimeAnnouncer
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Foreground Media3 service hosting the active [MediaSession] and starting/stopping
 * [TimeAnnouncer] across the service lifecycle.
 */
@AndroidEntryPoint
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    @Inject
    lateinit var playbackEngine: PlaybackEngine

    @Inject
    lateinit var timeAnnouncer: TimeAnnouncer

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val notificationProvider = DefaultMediaNotificationProvider(
            this,
            { DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID },
            DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID,
            R.string.player_notification_channel_name,
        ).apply {
            setSmallIcon(R.drawable.ic_notification)
        }
        setMediaNotificationProvider(notificationProvider)
        val session = playbackEngine.acquireSession(this)
        mediaSession = session
        addSession(session)
        timeAnnouncer.start()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!isPlaybackOngoing) {
            pauseAllPlayersAndStopSelf()
        }
    }

    override fun onDestroy() {
        timeAnnouncer.stop()
        mediaSession?.let { session ->
            if (isSessionAdded(session)) {
                removeSession(session)
            }
        }
        mediaSession = null
        playbackEngine.releaseSession()
        super.onDestroy()
    }
}
