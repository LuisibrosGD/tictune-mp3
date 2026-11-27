package app.tictune.timeannouncer

import android.app.Activity
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** El aviso de "la app vuelve al frente" contra el ciclo de vida de actividades de verdad. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ActivityAppForegroundSourceTest {

    private val subject = ActivityAppForegroundSource(ApplicationProvider.getApplicationContext())

    @Test
    fun `avisa al volver de otra pantalla, tanto si la tapaba entera como a medias`() = runTest {
        val activity = Robolectric.buildActivity(Activity::class.java).setup()
        var returns = 0
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            subject.returnsToForeground().collect { returns++ }
        }

        // Instalador a pantalla completa: la actividad se detiene y vuelve.
        activity.pause().stop()
        assertEquals(0, returns)
        activity.restart().start().resume()
        assertEquals(1, returns)

        // Instalador en forma de diálogo: la actividad solo se pausa.
        activity.pause().resume()
        assertEquals(2, returns)
    }

    @Test
    fun `deja de escuchar cuando se cancela la recogida`() = runTest {
        val activity = Robolectric.buildActivity(Activity::class.java).setup()
        var returns = 0
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            subject.returnsToForeground().collect { returns++ }
        }
        activity.pause().resume()
        assertEquals(1, returns)

        job.cancel()
        activity.pause().resume()

        assertEquals(1, returns)
    }
}
