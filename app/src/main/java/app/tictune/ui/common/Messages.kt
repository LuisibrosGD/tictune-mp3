package app.tictune.ui.common

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Los Snackbar de la app: sobreviven a la pantalla que los lanza (SPEC §4.1). */
@Stable
class Messages(private val hostState: SnackbarHostState, private val scope: CoroutineScope) {

    /** Reemplaza al mensaje anterior en vez de hacer cola. */
    fun show(text: String) {
        hostState.currentSnackbarData?.dismiss()
        scope.launch { hostState.showSnackbar(text) }
    }

    /**
     * Mensaje con una acción; devuelve `true` si se tocó. Se retira si se cancela quien lo espera,
     * así una acción nunca llega a una pantalla que ya no está.
     */
    suspend fun showWithAction(text: String, action: String): Boolean {
        hostState.currentSnackbarData?.dismiss()
        return hostState.showSnackbar(
            message = text,
            actionLabel = action,
            duration = SnackbarDuration.Long,
        ) == SnackbarResult.ActionPerformed
    }
}

val LocalMessages = staticCompositionLocalOf<Messages> { error("No hay Messages en la composición") }

/** Atiende los eventos de un ViewModel mientras la pantalla está a la vista; el último manda. */
@Composable
fun <T> CollectEvents(events: Flow<T>, onEvent: suspend (T) -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val handle by rememberUpdatedState(onEvent)
    LaunchedEffect(events, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            events.collectLatest { handle(it) }
        }
    }
}
