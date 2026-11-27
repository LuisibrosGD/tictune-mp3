package app.tictune.player

import android.media.AudioManager
import app.tictune.core.fake.FakeSettingsRepository
import app.tictune.core.model.AnnouncerSettings
import app.tictune.core.model.AppSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AudioFocusControllerTest {

    private class FakeAudioFocusGateway(
        var nextRequestResult: Int = AudioManager.AUDIOFOCUS_REQUEST_GRANTED,
    ) : AudioFocusGateway {
        var requestCount = 0
            private set
        var abandonCount = 0
            private set

        override fun requestFocus(listener: (Int) -> Unit): Int {
            requestCount++
            return nextRequestResult
        }

        override fun abandonFocus() {
            abandonCount++
        }
    }

    private class FakeFocusTarget : AudioFocusTarget {
        var playing = false
        var pauseCalls = 0
        var resumeCalls = 0
        var currentDuckGain = 1.0f
        val gainHistory = mutableListOf<Float>()

        override fun isActivelyPlaying(): Boolean = playing

        override fun pauseFromFocus() {
            pauseCalls++
            playing = false
        }

        override fun resumeFromFocus() {
            resumeCalls++
            playing = true
        }

        override fun setDuckGain(gain: Float) {
            currentDuckGain = gain
            gainHistory += gain
        }
    }

    @Test
    fun `requestFocus denies playback when system rejects focus`() = runTest {
        val gateway = FakeAudioFocusGateway(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        val settings = FakeSettingsRepository()
        val controller = AudioFocusController(
            audioFocusGateway = gateway,
            settingsRepository = settings,
            scope = backgroundScope,
            rampDurationMs = 0L,
        )

        assertFalse(controller.requestFocus())
        assertFalse(controller.hasFocus)
        assertEquals(1, gateway.requestCount)
    }

    @Test
    fun `AUDIOFOCUS_LOSS pauses permanently and does not resume on subsequent GAIN`() = runTest {
        val gateway = FakeAudioFocusGateway()
        val target = FakeFocusTarget().apply { playing = true }
        val controller = AudioFocusController(
            audioFocusGateway = gateway,
            settingsRepository = FakeSettingsRepository(),
            scope = backgroundScope,
            rampDurationMs = 0L,
        ).apply { attachTarget(target) }

        assertTrue(controller.requestFocus())
        controller.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)
        advanceUntilIdle()

        assertFalse(controller.hasFocus)
        assertEquals(1, target.pauseCalls)
        assertFalse(target.playing)

        controller.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
        advanceUntilIdle()

        assertEquals(0, target.resumeCalls)
        assertFalse(target.playing)
    }

    @Test
    fun `AUDIOFOCUS_LOSS_TRANSIENT pauses and GAIN resumes only if it was playing`() = runTest {
        val gateway = FakeAudioFocusGateway()
        val target = FakeFocusTarget().apply { playing = true }
        val controller = AudioFocusController(
            audioFocusGateway = gateway,
            settingsRepository = FakeSettingsRepository(),
            scope = backgroundScope,
            rampDurationMs = 0L,
        ).apply { attachTarget(target) }

        assertTrue(controller.requestFocus())
        controller.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        advanceUntilIdle()

        assertEquals(1, target.pauseCalls)
        assertFalse(target.playing)

        controller.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
        advanceUntilIdle()

        assertEquals(1, target.resumeCalls)
        assertTrue(target.playing)
    }

    @Test
    fun `AUDIOFOCUS_LOSS_TRANSIENT while paused does NOT resume on GAIN`() = runTest {
        val gateway = FakeAudioFocusGateway()
        val target = FakeFocusTarget().apply { playing = false }
        val controller = AudioFocusController(
            audioFocusGateway = gateway,
            settingsRepository = FakeSettingsRepository(),
            scope = backgroundScope,
            rampDurationMs = 0L,
        ).apply { attachTarget(target) }

        assertTrue(controller.requestFocus())
        controller.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        advanceUntilIdle()

        assertEquals(1, target.pauseCalls)

        controller.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
        advanceUntilIdle()

        assertEquals(0, target.resumeCalls)
        assertFalse(target.playing)
    }

    @Test
    fun `AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK ducks to musicDuckLevel without pausing and GAIN restores`() = runTest {
        val settings = FakeSettingsRepository(
            AppSettings(announcer = AnnouncerSettings(musicDuckLevel = 0.25f)),
        )
        val gateway = FakeAudioFocusGateway()
        val target = FakeFocusTarget().apply { playing = true }
        val controller = AudioFocusController(
            audioFocusGateway = gateway,
            settingsRepository = settings,
            scope = backgroundScope,
            rampDurationMs = 200L,
        ).apply { attachTarget(target) }
        advanceUntilIdle()

        assertTrue(controller.requestFocus())
        controller.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        advanceTimeBy(300L)
        runCurrent()

        assertEquals(0, target.pauseCalls)
        assertTrue(target.playing)
        assertEquals(0.25f, target.currentDuckGain, 0.001f)
        assertTrue(target.gainHistory.size > 1)

        controller.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
        advanceTimeBy(300L)
        runCurrent()

        assertEquals(1.0f, target.currentDuckGain, 0.001f)
        assertEquals(0, target.resumeCalls)
        assertTrue(target.playing)
    }

    @Test
    fun `user pause during transient loss cancels auto-resume on GAIN`() = runTest {
        val gateway = FakeAudioFocusGateway()
        val target = FakeFocusTarget().apply { playing = true }
        val controller = AudioFocusController(
            audioFocusGateway = gateway,
            settingsRepository = FakeSettingsRepository(),
            scope = backgroundScope,
            rampDurationMs = 0L,
        ).apply { attachTarget(target) }

        assertTrue(controller.requestFocus())
        controller.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        controller.onUserPause()
        controller.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
        advanceUntilIdle()

        assertEquals(0, target.resumeCalls)
        assertFalse(target.playing)
    }
}
