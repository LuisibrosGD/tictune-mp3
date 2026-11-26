package app.tictune.core.contract

import app.tictune.core.model.Album
import app.tictune.core.model.Artist
import app.tictune.core.model.ScanState
import app.tictune.core.model.SearchResults
import app.tictune.core.model.Song
import app.tictune.core.model.SongSort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** T4. Fuente: MediaStore. Todos los Flow se reemiten cuando MediaStore cambia (ContentObserver)
 *  o cambian las carpetas excluidas. Sin permiso de lectura, emiten listas vacías. */
interface LibraryRepository {
    val scanState: StateFlow<ScanState>
    fun observeSongs(sort: SongSort): Flow<List<Song>>
    fun observeAlbums(): Flow<List<Album>>                 // orden alfabético
    fun observeAlbum(albumId: Long): Flow<Album?>
    fun observeAlbumSongs(albumId: Long): Flow<List<Song>> // por número de pista, luego título
    fun observeArtists(): Flow<List<Artist>>               // orden alfabético
    fun observeArtist(artistId: Long): Flow<Artist?>
    fun observeArtistAlbums(artistId: Long): Flow<List<Album>>
    fun observeArtistSongs(artistId: Long): Flow<List<Song>>
    /** Todas las carpetas que contienen audio, incluidas las excluidas. */
    fun observeFolders(): Flow<List<String>>
    /** Mantiene el orden de `ids` y omite los que ya no existen. */
    suspend fun getSongsByIds(ids: List<Long>): List<Song>
    /** Sin distinguir mayúsculas ni tildes. Consulta vacía o en blanco → resultados vacíos. */
    suspend fun search(query: String): SearchResults
    /** Vuelve a consultar MediaStore y pide un escaneo de la carpeta Music. Se llama al conceder el permiso. */
    suspend fun rescan()
}