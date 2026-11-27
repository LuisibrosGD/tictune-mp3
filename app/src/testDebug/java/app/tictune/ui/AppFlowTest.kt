package app.tictune.ui

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.tictune.MainActivity
import app.tictune.player.PlaybackEngine
import app.tictune.player.PlaybackService
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Arranca la app real (Hilt, DataStore, Room y MediaStore vacío) y la recorre: sustituye lo que
 * un emulador comprobaría de la navegación.
 */
@RunWith(RobolectricTestRunner::class)
// Sin ancho fijo: con `w360dp` Robolectric agota la memoria al abrir un campo de texto en un diálogo.
@Config(sdk = [34], qualifiers = "h800dp")
class AppFlowTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val application = ApplicationProvider.getApplicationContext<Application>()

    /** Robolectric no sabe enlazar un MediaSessionService; el reproductor queda sin conectar. */
    @Before
    fun unbindableService() {
        shadowOf(application).declareComponentUnbindable(
            ComponentName(application, PlaybackService::class.java),
        )
    }

    private fun grantAudio() = shadowOf(application).grantPermissions(Manifest.permission.READ_MEDIA_AUDIO)

    private fun waitForText(text: String) {
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun tap(text: String) {
        waitForText(text)
        compose.onAllNodesWithText(text)[0].performClick()
    }

    private fun tapIcon(description: String) {
        compose.waitUntil(TIMEOUT_MS) {
            compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription(description).performClick()
    }

    @Test
    fun `sin permiso se muestra la pantalla de permisos`() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForText("Necesitamos acceso a tu música")
            compose.onNodeWithText("Permitir").assertExists()
        }
    }

    @Test
    fun `se recorren las pestanas, buscar y todos los ajustes`() {
        grantAudio()
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForText("No encontramos música en tu teléfono")

            tap("Álbumes")
            waitForText("No encontramos música en tu teléfono")
            tap("Artistas")
            waitForText("No encontramos música en tu teléfono")
            tap("Playlists")
            waitForText("Aún no tienes playlists")

            tap("Crear playlist")
            waitForText("Ponle un nombre a tu playlist")
            tap("Cancelar")

            tapIcon("Buscar")
            waitForText("Busca canciones, álbumes o artistas")
            tapIcon("Atrás")

            tapIcon("Ajustes")
            waitForText("Elige el color de la app")
            tap("Menta")
            tap("Oscuro")
            compose.onNodeWithText("Reescanear biblioteca").performScrollTo()
            tap("Reescanear biblioteca")
            waitForText("Biblioteca actualizada")
            tap("Carpetas excluidas")
            waitForText("No hay carpetas con música")
            tapIcon("Atrás")
            tapIcon("Abrir Decir la hora")
            waitForText("Alinear al reloj")
            compose.onNodeWithText("Probar").performScrollTo().assertExists()
            tapIcon("Atrás")
            waitForText("Elige el color de la app")
            tapIcon("Atrás")
            waitForText("Aún no tienes playlists")
        }
    }

    @Test
    fun `crear una playlist abre su detalle y se puede eliminar`() {
        grantAudio()
        ActivityScenario.launch(MainActivity::class.java).use {
            tap("Playlists")
            tap("Crear playlist")
            waitForText("Ponle un nombre a tu playlist")
            compose.onNodeWithText("Nombre").performTextInput("Viaje")
            tap("Crear")

            waitForText("Esta playlist está vacía")
            compose.onNodeWithText("Reproducir").assertIsNotEnabled()

            tapIcon("Más opciones")
            tap("Eliminar")
            waitForText("¿Eliminar «Viaje»?")
            tap("Eliminar")

            waitForText("Aún no tienes playlists")
        }
    }

    @Test
    fun `cada pestana conserva su pila y atras vuelve a Canciones`() {
        grantAudio()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            tap("Playlists")
            tap("Crear playlist")
            waitForText("Ponle un nombre a tu playlist")
            compose.onNodeWithText("Nombre").performTextInput("Ruta")
            tap("Crear")
            waitForText("Esta playlist está vacía")
            assertTabSelected("Playlists")

            tap("Canciones")
            waitForText("No encontramos música en tu teléfono")
            assertTabSelected("Canciones")

            tap("Playlists")
            waitForText("Esta playlist está vacía")
            assertTabSelected("Playlists")

            // Tocar otra vez la pestaña abierta vuelve a su raíz.
            tap("Playlists")
            waitForText("Nueva playlist")
            assertTabSelected("Playlists")

            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitForText("No encontramos música en tu teléfono")
            assertTabSelected("Canciones")
        }
    }

    /** Con el `TimeAnnouncer` real y sin servicio que lo arranque: ni «Apagado» ni Probar mudo. */
    @Test
    fun `decir la hora sin el servicio queda en pausa y Probar avisa`() {
        grantAudio()
        ActivityScenario.launch(MainActivity::class.java).use {
            tapIcon("Ajustes")
            tapIcon("Abrir Decir la hora")
            waitForText("Apagado")

            tap("Solo mientras suena música")
            waitForText("En pausa")

            compose.onNodeWithText("Probar").performScrollTo().assertIsEnabled()
            tap("Probar")
            waitForText("La voz aún no está lista")
        }
    }

    @Test
    fun `tocar la notificacion abre el reproductor`() {
        grantAudio()
        val intent = Intent(application, MainActivity::class.java)
            .putExtra(PlaybackEngine.EXTRA_OPEN_PLAYER, true)
        ActivityScenario.launch<MainActivity>(intent).use {
            waitForText("Reproduciendo")
            tapIcon("Bajar")
            waitForText("No encontramos música en tu teléfono")
        }
    }

    private fun assertTabSelected(label: String) {
        compose.waitForIdle()
        compose.onNode(hasText(label) and isSelectable()).assertIsSelected()
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
