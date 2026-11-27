package app.tictune.library

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaStoreDataSourceTest {

    @Test
    fun `sin permiso no devuelve canciones`() = runTest {
        val source = MediaStoreDataSource(
            RuntimeEnvironment.getApplication(),
            UnconfinedTestDispatcher(testScheduler),
        )

        assertTrue(source.queryTracks().isEmpty())
    }

    @Test
    fun `sin permiso el flujo emite una lista vacia`() = runTest {
        val source = MediaStoreDataSource(
            RuntimeEnvironment.getApplication(),
            UnconfinedTestDispatcher(testScheduler),
        )

        val tracks = withTimeout(5_000) { source.observeTracks().first() }

        assertTrue(tracks.isEmpty())
    }
}
