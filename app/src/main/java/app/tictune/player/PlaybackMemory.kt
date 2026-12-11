package app.tictune.player

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.tictune.core.contract.LibraryRepository
import app.tictune.core.contract.PlayerController
import app.tictune.core.model.QueueSource
import app.tictune.core.model.RepeatMode
import app.tictune.core.model.SourceKind
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** «Seguir donde quedé»: guarda la cola, la canción y el minuto, y los repone al abrir la app. */
@Singleton
class PlaybackMemory(
    private val playerController: PlayerController,
    private val libraryRepository: LibraryRepository,
    private val dataStore: DataStore<Preferences>,
    dispatcher: CoroutineDispatcher,
) {

    @Inject
    constructor(
        playerController: PlayerController,
        libraryRepository: LibraryRepository,
        dataStore: DataStore<Preferences>,
    ) : this(playerController, libraryRepository, dataStore, Dispatchers.Main)

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private var started = false

    private data class Snapshot(
        val ids: List<Long>,
        val index: Int,
        val positionMs: Long,
        val isPlaying: Boolean,
        val shuffle: Boolean,
        val repeatMode: RepeatMode,
        val source: QueueSource?,
    )

    /**
     * Llamar cada vez que la app se muestra: repone lo guardado si no hay nada cargado (por ejemplo,
     * tras descartar la notificación sin que muera el proceso). La primera vez empieza a guardar.
     */
    fun start() {
        val firstTime = !started
        started = true
        scope.launch {
            restore()
            if (firstTime) save()
        }
    }

    private suspend fun restore() {
        if (playerController.queue.value.isNotEmpty()) return
        val saved = try {
            dataStore.data.first()
        } catch (_: IOException) {
            return
        }
        val ids = saved[QUEUE].orEmpty().split(',').mapNotNull(String::toLongOrNull)
        if (ids.isEmpty()) return
        // Sin permiso o con canciones borradas vuelven menos: se omiten las que falten.
        val songs = libraryRepository.getSongsByIds(ids)
        if (songs.isEmpty()) return
        val currentId = ids.getOrNull(saved[INDEX] ?: 0)
        val index = songs.indexOfFirst { it.id == currentId }
        playerController.restoreQueue(
            songs = songs,
            startIndex = index.coerceAtLeast(0),
            positionMs = if (index >= 0) saved[POSITION] ?: 0L else 0L,
            shuffle = saved[SHUFFLE] ?: false,
            repeatMode = RepeatMode.entries.firstOrNull { it.name == saved[REPEAT] } ?: RepeatMode.OFF,
            source = SourceKind.entries.firstOrNull { it.name == saved[SOURCE_KIND] }
                ?.let { QueueSource(it, saved[SOURCE_NAME].orEmpty()) },
        )
    }

    private suspend fun save() {
        combine(playerController.queue, playerController.playbackState) { queue, state ->
            Snapshot(
                ids = queue.map { it.song.id },
                index = state.currentIndex,
                positionMs = state.positionMs,
                isPlaying = state.isPlaying,
                shuffle = state.shuffleEnabled,
                repeatMode = state.repeatMode,
                source = state.source,
            )
        }
            // Sonando basta guardar el minuto cada pocos segundos; en pausa, exacto.
            .distinctUntilChangedBy {
                if (it.isPlaying) it.copy(positionMs = it.positionMs / SAVE_STEP_MS) else it
            }
            .collect { snapshot ->
                // Una cola vacía es el servicio cerrado: no debe borrar lo guardado.
                if (snapshot.ids.isEmpty() || snapshot.index !in snapshot.ids.indices) return@collect
                try {
                    dataStore.edit {
                        it[QUEUE] = snapshot.ids.joinToString(",")
                        it[INDEX] = snapshot.index
                        it[POSITION] = snapshot.positionMs
                        it[SHUFFLE] = snapshot.shuffle
                        it[REPEAT] = snapshot.repeatMode.name
                        it[SOURCE_KIND] = snapshot.source?.kind?.name.orEmpty()
                        it[SOURCE_NAME] = snapshot.source?.name.orEmpty()
                    }
                } catch (_: IOException) {
                    // Sin disco no se recuerda esta vez; la reproducción sigue igual.
                }
            }
    }

    private companion object {
        const val SAVE_STEP_MS = 5_000L
        val QUEUE = stringPreferencesKey("last_queue")
        val INDEX = intPreferencesKey("last_index")
        val POSITION = longPreferencesKey("last_position_ms")
        val SHUFFLE = booleanPreferencesKey("last_shuffle")
        val REPEAT = stringPreferencesKey("last_repeat")
        val SOURCE_KIND = stringPreferencesKey("last_source_kind")
        val SOURCE_NAME = stringPreferencesKey("last_source_name")
    }
}
