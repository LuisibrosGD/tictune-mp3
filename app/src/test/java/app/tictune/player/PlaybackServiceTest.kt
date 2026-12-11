package app.tictune.player

import android.content.Intent
import android.os.Looper
import androidx.media3.session.MediaSession
import app.tictune.core.contract.TimeAnnouncer
import app.tictune.core.model.AnnouncerStatus
import app.tictune.core.model.TtsVoice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlaybackServiceTest {

    private class RecordingTimeAnnouncer : TimeAnnouncer {
        var startCount = 0
        var stopCount = 0
        override val status: StateFlow<AnnouncerStatus> = MutableStateFlow(AnnouncerStatus())
        override val voices: StateFlow<List<TtsVoice>> = MutableStateFlow(emptyList())
        override fun start() {
            startCount++
        }
        override fun stop() {
            stopCount++
        }
        override suspend fun speakTest(): Boolean = true
    }

    @Test
    fun `onCreate registers session and onDestroy stops TimeAnnouncer and clears session`() {
        val controller = Robolectric.buildService(PlaybackService::class.java)
        val service = controller.get()
        val recorder = RecordingTimeAnnouncer()

        controller.create()
        try {
            assertNotNull(service.playbackEngine)
            assertEquals(1, service.sessions.size)

            service.timeAnnouncer = recorder
        } finally {
            controller.destroy()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }

        assertEquals(1, recorder.stopCount)
        assertTrue(service.sessions.isEmpty())
        assertFalse(service.playbackEngine.isPlaying.value)
    }

    @Test
    fun `stop requested by the notification being dismissed stops the service`() {
        val controller = Robolectric.buildService(PlaybackService::class.java).create()
        val service = controller.get()
        try {
            service.playbackEngine.onStopRequested?.invoke()
            Shadows.shadowOf(Looper.getMainLooper()).idle()

            assertTrue(Shadows.shadowOf(service).isStoppedBySelf)
        } finally {
            controller.destroy()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `the system media player receives both ten second buttons`() {
        val controller = Robolectric.buildService(PlaybackService::class.java).create()
        val service = controller.get()
        try {
            var names = emptyList<String>()
            repeat(200) {
                if (names.size == 2) return@repeat
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(10)
                names = platformCustomActions(service.sessions.single())
            }

            assertEquals(listOf("Retroceder 10 segundos", "Adelantar 10 segundos"), names)
        } finally {
            controller.destroy()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }
    }

    /**
     * Acciones personalizadas que Media3 publica en la sesión de plataforma, lo único que dibuja el
     * reproductor de Android 13+. Por reflexión: Robolectric no deja leerlas con un MediaController.
     */
    private fun platformCustomActions(session: MediaSession): List<String> {
        fun Any.field(name: String): Any = generateSequence<Class<*>>(javaClass) { it.superclass }
            .firstNotNullOf { type -> type.declaredFields.firstOrNull { it.name == name } }
            .apply { isAccessible = true }
            .get(this)!!

        val impl = session.field("impl")
        val stub = impl.field("sessionLegacyStub")
        val build = stub.javaClass.declaredMethods.single { it.name == "createPlaybackStateCompat" }
        build.isAccessible = true
        val state = build.invoke(stub, impl.field("playerWrapper"))!!
        val actions = state.javaClass.getMethod("getCustomActions").apply { isAccessible = true }
            .invoke(state) as List<*>
        return actions.map { action ->
            action!!.javaClass.getMethod("getName").apply { isAccessible = true }.invoke(action).toString()
        }
    }

    @Test
    fun `onTaskRemoved stops service when idle`() {
        val controller = Robolectric.buildService(PlaybackService::class.java).create()
        val service = controller.get()
        try {
            assertFalse(service.isPlaybackOngoing)
            service.onTaskRemoved(Intent(Intent.ACTION_MAIN))
            Shadows.shadowOf(Looper.getMainLooper()).idle()

            assertTrue(Shadows.shadowOf(service).isStoppedBySelf)
        } finally {
            controller.destroy()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }
    }
}
