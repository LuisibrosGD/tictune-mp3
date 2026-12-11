package app.tictune.ui.components

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

private val SwipeThreshold = 56.dp

/** Deslizar a la izquierda pasa a la siguiente; a la derecha, a la anterior. */
@Composable
fun Modifier.swipeToSkip(onNext: () -> Unit, onPrevious: () -> Unit): Modifier {
    val next by rememberUpdatedState(onNext)
    val previous by rememberUpdatedState(onPrevious)
    return pointerInput(Unit) {
        var dragged = 0f
        detectHorizontalDragGestures(
            onDragStart = { dragged = 0f },
            onDragEnd = {
                if (dragged < -SwipeThreshold.toPx()) next()
                if (dragged > SwipeThreshold.toPx()) previous()
            },
        ) { change, amount ->
            change.consume()
            dragged += amount
        }
    }
}
