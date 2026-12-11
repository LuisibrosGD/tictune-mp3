package app.tictune.core.contract

import app.tictune.core.model.PlaybackState
import app.tictune.core.model.QueueEntry
import app.tictune.core.model.QueueSource
import app.tictune.core.model.RepeatMode
import app.tictune.core.model.Song
import kotlinx.coroutines.flow.StateFlow

/** T2. Lo usa la UI. Implementado con MediaController conectado a PlaybackService.
 *  Los métodos no bloquean: si aún no hay conexión, la orden se ejecuta al conectar.
 *  Índices = posiciones en `queue`, que siempre está en ORDEN DE REPRODUCCIÓN (también con aleatorio). */
interface PlayerController {
    val playbackState: StateFlow<PlaybackState>   // positionMs se actualiza al menos cada 500 ms mientras suena
    val queue: StateFlow<List<QueueEntry>>
    /** Reemplaza la cola. Con shuffle = true activa aleatorio y empieza por una canción al azar.
     *  Con keepShuffle = true se conserva el modo aleatorio actual (se ignora `shuffle`) y se empieza
     *  en `startIndex`: es lo que pasa al tocar una canción de una lista. */
    fun playSongs(
        songs: List<Song>,
        startIndex: Int = 0,
        shuffle: Boolean = false,
        keepShuffle: Boolean = false,
        source: QueueSource? = null,
    )
    /** Repone una cola guardada, en pausa. No hace nada si ya hay una cola cargada. */
    fun restoreQueue(
        songs: List<Song>,
        startIndex: Int,
        positionMs: Long,
        shuffle: Boolean,
        repeatMode: RepeatMode,
        source: QueueSource? = null,
    )
    fun play()
    fun pause()
    fun togglePlayPause()
    fun skipToNext()
    /** Si la posición es > 3 s, vuelve al inicio de la canción; si no, va a la anterior. */
    fun skipToPrevious()
    fun seekTo(positionMs: Long)
    fun skipToQueueIndex(index: Int)
    fun setShuffleEnabled(enabled: Boolean)
    fun setRepeatMode(mode: RepeatMode)
    fun moveQueueItem(fromIndex: Int, toIndex: Int)
    fun removeQueueItem(index: Int)               // quitar la actual pasa a la siguiente
}