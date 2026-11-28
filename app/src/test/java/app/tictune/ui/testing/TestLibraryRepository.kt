package app.tictune.ui.testing

import app.tictune.core.contract.LibraryRepository
import app.tictune.core.fake.FakeLibraryRepository
import app.tictune.core.model.Album
import app.tictune.core.model.Artist
import app.tictune.core.model.ScanState
import app.tictune.core.model.SearchResults
import app.tictune.core.model.Song
import app.tictune.core.model.SongSort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * El fake de core con lo que los tests necesitan cambiar en caliente: borrar archivos, simular el
 * escaneo y contar las llamadas.
 */
class TestLibraryRepository(
    private val delegate: FakeLibraryRepository = FakeLibraryRepository(),
) : LibraryRepository by delegate {

    private val removedSongIds = MutableStateFlow<Set<Long>>(emptySet())
    val folders = MutableStateFlow(listOf("Music/Costa Verde/", "Music/Notas de voz/"))
    override val scanState = MutableStateFlow(ScanState.IDLE)
    val searches = mutableListOf<String>()
    var rescans = 0

    suspend fun allSongs(): List<Song> = delegate.observeSongs(SongSort.TITLE).first()

    /** Simula que esos archivos se borraron del teléfono. */
    fun remove(vararg songIds: Long) {
        removedSongIds.value += songIds.toSet()
    }

    suspend fun removeAll() {
        removedSongIds.value = allSongs().map { it.id }.toSet()
    }

    private fun Flow<List<Song>>.present(): Flow<List<Song>> =
        combine(this, removedSongIds) { songs, removed -> songs.filterNot { it.id in removed } }

    override fun observeSongs(sort: SongSort): Flow<List<Song>> = delegate.observeSongs(sort).present()

    override fun observeAlbumSongs(albumId: Long): Flow<List<Song>> =
        delegate.observeAlbumSongs(albumId).present()

    override fun observeArtistSongs(artistId: Long): Flow<List<Song>> =
        delegate.observeArtistSongs(artistId).present()

    override fun observeAlbum(albumId: Long): Flow<Album?> =
        combine(delegate.observeAlbum(albumId), observeAlbumSongs(albumId)) { album, songs ->
            album?.takeIf { songs.isNotEmpty() }
        }

    override fun observeArtist(artistId: Long): Flow<Artist?> =
        combine(delegate.observeArtist(artistId), observeArtistSongs(artistId)) { artist, songs ->
            artist?.takeIf { songs.isNotEmpty() }
        }

    override fun observeAlbums(): Flow<List<Album>> =
        combine(delegate.observeAlbums(), observeSongs(SongSort.TITLE)) { albums, songs ->
            albums.filter { album -> songs.any { it.albumId == album.id } }
        }

    override fun observeArtists(): Flow<List<Artist>> =
        combine(delegate.observeArtists(), observeSongs(SongSort.TITLE)) { artists, songs ->
            artists.filter { artist -> songs.any { it.artistId == artist.id } }
        }

    override fun observeFolders(): Flow<List<String>> = folders.map { it }

    override suspend fun search(query: String): SearchResults {
        searches += query
        return delegate.search(query)
    }

    override suspend fun rescan() {
        rescans++
    }
}
