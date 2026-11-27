package app.tictune.library

import app.tictune.core.model.Song
import kotlinx.coroutines.flow.Flow

data class LibraryTrack(val song: Song, val year: Int?, val discNumber: Int? = null)

interface LibraryDataSource {
    fun observeTracks(): Flow<List<LibraryTrack>>
    suspend fun queryTracks(): List<LibraryTrack>
    suspend fun rescan()
}
