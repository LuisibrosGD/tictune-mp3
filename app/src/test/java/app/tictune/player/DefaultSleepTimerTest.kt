package app.tictune.player

import app.tictune.core.fake.FakeLibraryRepository
import app.tictune.core.fake.FakePlayerController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultSleepTimerTest {

    @Test
    fun `counts down and pauses the music when time is up`() = runTest {
        val player = FakePlayerController()
        val timer = DefaultSleepTimer(player, StandardTestDispatcher(testScheduler))
        player.playSongs(FakeLibraryRepository().observeSongs(app.tictune.core.model.SongSort.TITLE).first())

        timer.start(2)
        runCurrent()
        assertEquals(2, timer.minutesLeft.value)
        advanceTimeBy(60_001)
        assertEquals(1, timer.minutesLeft.value)
        assertTrue(player.playbackState.value.isPlaying)
        advanceTimeBy(60_000)

        assertNull(timer.minutesLeft.value)
        assertFalse(player.playbackState.value.isPlaying)
    }

    @Test
    fun `cancel keeps the music playing`() = runTest {
        val player = FakePlayerController()
        val timer = DefaultSleepTimer(player, StandardTestDispatcher(testScheduler))
        player.playSongs(FakeLibraryRepository().observeSongs(app.tictune.core.model.SongSort.TITLE).first())

        timer.start(1)
        runCurrent()
        timer.cancel()
        advanceTimeBy(120_000)

        assertNull(timer.minutesLeft.value)
        assertTrue(player.playbackState.value.isPlaying)
    }
}
