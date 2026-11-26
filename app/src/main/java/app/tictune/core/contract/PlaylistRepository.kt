package app.tictune.core.contract

import app.tictune.core.model.Playlist
import app.tictune.core.model.Song
import kotlinx.coroutines.flow.Flow

/** T4. Room. Una canción aparece como máximo una vez por playlist. */
interface PlaylistRepository {
    fun observePlaylists(): Flow<List<Playlist>>           // más reciente actualizada primero
    fun observePlaylist(playlistId: Long): Flow<Playlist?>
    /** En el orden guardado; omite canciones que ya no están en MediaStore. */
    fun observePlaylistSongs(playlistId: Long): Flow<List<Song>>
    /** Nombre recortado; en blanco → IllegalArgumentException. Devuelve el id. */
    suspend fun create(name: String): Long
    suspend fun rename(playlistId: Long, name: String)
    suspend fun delete(playlistId: Long)
    /** Agrega al final las que no estén ya. Devuelve cuántas agregó. */
    suspend fun addSongs(playlistId: Long, songIds: List<Long>): Int
    suspend fun insertSong(playlistId: Long, songId: Long, index: Int)  // para "Deshacer"
    suspend fun removeSong(playlistId: Long, songId: Long)
    suspend fun moveSong(playlistId: Long, fromIndex: Int, toIndex: Int)
}