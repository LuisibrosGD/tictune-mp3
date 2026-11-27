package app.tictune.ui.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import app.tictune.R

/** Hueco que ocupa una fila en la lista visible. */
data class RowBounds(val key: Any, val offset: Int, val size: Int)

fun <T> List<T>.moved(fromIndex: Int, toIndex: Int): List<T> {
    if (fromIndex !in indices || toIndex !in indices) return this
    return toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
}

fun rowUnder(rows: List<RowBounds>, centerY: Float): RowBounds? =
    rows.firstOrNull { centerY >= it.offset && centerY < it.offset + it.size }

/**
 * Reordenar arrastrando en una `LazyColumn`. La lista se mueve en pantalla mientras dura el
 * arrastre y [onDrop] se llama una sola vez, al soltar.
 */
@Stable
class ReorderState<T : Any>(
    private val listState: LazyListState,
    private val source: () -> List<T>,
    private val keyOf: (T) -> Any,
    private val onDrop: (key: Any, toIndex: Int) -> Unit,
) {
    private data class Reordered(val baseKeys: List<Any>, val keys: List<Any>)

    /**
     * Orden en pantalla; deja de valer cuando la fuente cambia qué filas hay o en qué orden. Un
     * cambio dentro de una fila (empieza otra canción) no interrumpe el arrastre.
     */
    private var reordered by mutableStateOf<Reordered?>(null)

    var draggedKey by mutableStateOf<Any?>(null)
        private set

    /** Desplazamiento de la fila arrastrada respecto al hueco que ocupa. */
    var dragOffset by mutableFloatStateOf(0f)
        private set

    private var indexBeforeSwap: Int? = null

    /** La fila arrastrada asoma por un borde de la lista: hay que desplazarla. */
    var isAtEdge by mutableStateOf(false)
        private set

    val items: List<T> by derivedStateOf {
        val current = source()
        val local = reordered
        if (local == null || current.map(keyOf) != local.baseKeys) {
            current
        } else {
            val byKey = current.associateBy(keyOf)
            local.keys.map(byKey::getValue)
        }
    }

    private fun keys(): List<Any> = items.map(keyOf)

    /** Descarta el orden en pantalla en cuanto la fuente pasa a otro: no debe reaparecer. */
    fun forgetStaleOrder() {
        val local = reordered ?: return
        if (source().map(keyOf) != local.baseKeys) reordered = null
    }

    fun start(key: Any) {
        reordered = Reordered(source().map(keyOf), keys())
        draggedKey = key
        dragOffset = 0f
        indexBeforeSwap = null
    }

    fun drag(deltaY: Float) {
        dragOffset += deltaY
        swapIfNeeded()
        isAtEdge = edgeOverscroll() != 0f
    }

    private fun swapIfNeeded() {
        val key = draggedKey ?: return
        val local = reordered ?: return
        val visible = listState.layoutInfo.visibleItemsInfo
        val dragged = visible.firstOrNull { it.key == key } ?: return
        // La lista aún no se ha vuelto a medir tras el último intercambio.
        if (dragged.index == indexBeforeSwap) return

        val reorderable = keys().toSet()
        val rows = visible.filter { it.key in reorderable }.map { RowBounds(it.key, it.offset, it.size) }
        val centerY = dragged.offset + dragged.size / 2f + dragOffset
        val target = rowUnder(rows, centerY)?.takeIf { it.key != key } ?: return

        val order = keys()
        val from = order.indexOf(key)
        val to = order.indexOf(target.key)
        if (from < 0 || to < 0) return
        val newOffset = if (to > from) target.offset + target.size - dragged.size else target.offset
        // Si se mueve la primera fila visible, la lista no debe saltar detrás de ella.
        val firstIndex = listState.firstVisibleItemIndex
        if (dragged.index == firstIndex || visible.firstOrNull { it.key == target.key }?.index == firstIndex) {
            listState.requestScrollToItem(firstIndex, listState.firstVisibleItemScrollOffset)
        }
        reordered = local.copy(keys = local.keys.moved(from, to))
        dragOffset += dragged.offset - newOffset
        indexBeforeSwap = dragged.index
    }

    /** Cuánto desplazar la lista para que la fila arrastrada no se salga por un borde. */
    private fun edgeOverscroll(): Float {
        val info = listState.layoutInfo
        val dragged = info.visibleItemsInfo.firstOrNull { it.key == draggedKey } ?: return 0f
        val top = dragged.offset + dragOffset
        val bottom = top + dragged.size
        return when {
            dragOffset < 0 && top < info.viewportStartOffset -> top - info.viewportStartOffset
            dragOffset > 0 && bottom > info.viewportEndOffset -> bottom - info.viewportEndOffset
            else -> 0f
        }
    }

    /** Desplaza la lista, un paso por fotograma, mientras la fila siga en un borde. */
    suspend fun autoScroll() {
        while (isAtEdge) {
            withFrameNanos { }
            val consumed = listState.scrollBy(edgeOverscroll() * AUTO_SCROLL_FACTOR)
            dragOffset += consumed
            swapIfNeeded()
            // Sin recorrido no hay nada que desplazar hasta que el dedo vuelva a moverse.
            isAtEdge = consumed != 0f && edgeOverscroll() != 0f
        }
    }

    fun end() {
        val key = draggedKey ?: return
        reset()
        val to = keys().indexOf(key)
        if (to >= 0 && to != source().map(keyOf).indexOf(key)) onDrop(key, to)
    }

    fun cancel() {
        reordered = null
        reset()
    }

    private fun reset() {
        draggedKey = null
        dragOffset = 0f
        isAtEdge = false
    }

    /** Alternativa sin arrastre para lectores de pantalla. */
    fun moveBy(key: Any, steps: Int) {
        val to = keys().indexOf(key) + steps
        if (to in items.indices) onDrop(key, to)
    }

    private companion object {
        const val AUTO_SCROLL_FACTOR = 0.2f
    }
}

@Composable
fun <T : Any> rememberReorderState(
    listState: LazyListState,
    items: List<T>,
    keyOf: (T) -> Any,
    onDrop: (key: Any, toIndex: Int) -> Unit,
): ReorderState<T> {
    val source = rememberUpdatedState(items)
    val drop = rememberUpdatedState(onDrop)
    val state = remember(listState) {
        ReorderState(listState, { source.value }, keyOf) { key, index -> drop.value(key, index) }
    }
    LaunchedEffect(state, items) { state.forgetStaleOrder() }
    LaunchedEffect(state, state.isAtEdge) { state.autoScroll() }
    return state
}

/** La fila arrastrada va por encima y sigue al dedo; las demás se recolocan con animación. */
@Composable
fun <T : Any> Modifier.reorderableItem(scope: LazyItemScope, state: ReorderState<T>, key: Any): Modifier =
    if (state.draggedKey == key) {
        zIndex(1f).graphicsLayer { translationY = state.dragOffset }
    } else {
        with(scope) { animateItem() }
    }

@Composable
fun <T : Any> Modifier.dragHandle(state: ReorderState<T>, key: Any, title: String): Modifier {
    val description = stringResource(R.string.drag_handle, title)
    val moveUp = stringResource(R.string.drag_move_up)
    val moveDown = stringResource(R.string.drag_move_down)
    return this
        // Nodo propio: la fila es pulsable y, si no, absorbería el asa y sus acciones.
        .semantics(mergeDescendants = true) {
            contentDescription = description
            customActions = listOf(
                CustomAccessibilityAction(moveUp) { state.moveBy(key, -1); true },
                CustomAccessibilityAction(moveDown) { state.moveBy(key, 1); true },
            )
        }
        .pointerInput(state, key) {
            detectDragGestures(
                onDragStart = { state.start(key) },
                onDrag = { change, amount ->
                    change.consume()
                    state.drag(amount.y)
                },
                onDragEnd = { state.end() },
                onDragCancel = { state.cancel() },
            )
        }
}
