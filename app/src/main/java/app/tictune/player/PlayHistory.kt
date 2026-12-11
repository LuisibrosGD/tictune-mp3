package app.tictune.player

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import app.tictune.core.contract.PlayerController
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Qué se ha escuchado: cuántas veces y cuándo por última vez. Cuenta una reproducción cuando la
 * canción lleva 30 s sonando, o la mitad si es más corta.
 */
@Singleton
class PlayHistory(
    private val playerController: PlayerController,
    private val dataStore: DataStore<Preferences>,
    private val clock: Clock,
    dispatcher: CoroutineDispatcher,
) {

    @Inject
    constructor(
        playerController: PlayerController,
        @ApplicationContext context: Context,
        clock: Clock,
    ) : this(
        playerController,
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            produceFile = { context.preferencesDataStoreFile("tictune_history") },
        ),
        clock,
        Dispatchers.Main,
    )

    private data class Play(val songId: Long, val count: Int, val lastMs: Long)

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private var started = false

    private val plays: Flow<List<Play>> = dataStore.data.map { decode(it[PLAYS].orEmpty()) }

    /** Ids de las más escuchadas, la primera la que más. */
    val mostPlayed: Flow<List<Long>> = plays.map { all ->
        all.sortedWith(compareByDescending<Play> { it.count }.thenByDescending { it.lastMs })
            .take(LIST_SIZE)
            .map { it.songId }
    }

    /** Ids de las escuchadas hace menos, la primera la última. */
    val recent: Flow<List<Long>> = plays.map { all ->
        all.sortedByDescending { it.lastMs }.take(LIST_SIZE).map { it.songId }
    }

    /** Empieza a contar. Llamarlo más de una vez no hace nada. */
    fun start() {
        if (started) return
        started = true
        scope.launch {
            var songId: Long? = null
            var lastPositionMs = 0L
            var counted = false
            playerController.playbackState.collect { state ->
                val id = state.currentSong?.id
                // Otra canción, o la misma desde el principio (repetir una): vuelve a contar.
                val restarted = state.positionMs < RESTART_MS && lastPositionMs >= RESTART_MS
                if (id != songId || restarted) counted = false
                songId = id
                lastPositionMs = state.positionMs
                if (id == null || counted || !state.isPlaying) return@collect
                val needed = if (state.durationMs > 0) min(COUNT_AFTER_MS, state.durationMs / 2) else COUNT_AFTER_MS
                if (state.positionMs >= needed) {
                    counted = true
                    record(id)
                }
            }
        }
    }

    private suspend fun record(songId: Long) {
        try {
            dataStore.edit { preferences ->
                val all = decode(preferences[PLAYS].orEmpty()).associateBy { it.songId }.toMutableMap()
                val count = (all[songId]?.count ?: 0) + 1
                all[songId] = Play(songId, count, clock.millis())
                preferences[PLAYS] = all.values.joinToString(";") { "${it.songId},${it.count},${it.lastMs}" }
            }
        } catch (_: IOException) {
            // Sin disco no se cuenta esta vez; la reproducción sigue igual.
        }
    }

    private fun decode(text: String): List<Play> = text.split(';').mapNotNull { entry ->
        val parts = entry.split(',')
        val id = parts.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
        val count = parts.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
        val last = parts.getOrNull(2)?.toLongOrNull() ?: return@mapNotNull null
        Play(id, count, last)
    }

    private companion object {
        const val COUNT_AFTER_MS = 30_000L
        const val RESTART_MS = 2_000L
        const val LIST_SIZE = 50
        val PLAYS = stringPreferencesKey("plays")
    }
}
