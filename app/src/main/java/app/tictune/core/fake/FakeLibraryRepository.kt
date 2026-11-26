package app.tictune.core.fake

import app.tictune.core.contract.LibraryRepository
import app.tictune.core.model.Album
import app.tictune.core.model.Artist
import app.tictune.core.model.ScanState
import app.tictune.core.model.SearchResults
import app.tictune.core.model.Song
import app.tictune.core.model.SongSort
import java.text.Normalizer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

class FakeLibraryRepository : LibraryRepository {

    private data class AlbumSpec(
        val id: Long,
        val title: String,
        val artistId: Long,
        val artistName: String,
        val year: Int,
        val folder: String,
        val songs: List<String>,
    )

    private val albumSpecs = listOf(
        AlbumSpec(
            id = 101,
            title = "Costa Verde",
            artistId = 1,
            artistName = "Lucía Mar",
            year = 2019,
            folder = "Music/Costa Verde/",
            songs = listOf("Marea de enero", "Sal y viento", "La otra orilla", "Costa verde", "Noche de luna", "Vuelvo al mar"),
        ),
        AlbumSpec(
            id = 102,
            title = "Rutas del Sur",
            artistId = 2,
            artistName = "Los Andes Eléctricos",
            year = 2021,
            folder = "Music/Rutas del Sur/",
            songs = listOf("Camino largo", "Altura", "Piedra y sol", "Ruta 40", "Cielo andino", "Adiós al valle"),
        ),
        AlbumSpec(
            id = 103,
            title = "Café de Medianoche",
            artistId = 3,
            artistName = "Café de Medianoche",
            year = 2018,
            folder = "Music/Café de Medianoche/",
            songs = listOf("Café de medianoche", "Sabor amargo", "Llueve en la ciudad", "Taza vacía", "Ultima ronda", "Acordes de humo"),
        ),
        AlbumSpec(
            id = 104,
            title = "Marea Baja",
            artistId = 4,
            artistName = "Trío del Puerto",
            year = 2022,
            folder = "Music/Marea Baja/",
            songs = listOf("Marea baja", "Barco viejo", "Norte", "Puerto callado", "Farol", "Regreso"),
        ),
        AlbumSpec(
            id = 105,
            title = "Ciudad Dormida",
            artistId = 1,
            artistName = "Lucía Mar",
            year = 2024,
            folder = "Music/Ciudad Dormida/",
            songs = listOf("Ciudad dormida", "Avenida gris", "Balcón", "Madrugada", "Luces lejanas", "Último tren"),
        ),
    )

    private val allSongs: List<Song> = buildList {
        var songId = 1001L
        albumSpecs.forEach { album ->
            album.songs.forEachIndexed { index, title ->
                add(
                    Song(
                        id = songId,
                        title = title,
                        artist = album.artistName,
                        artistId = album.artistId,
                        album = album.title,
                        albumId = album.id,
                        durationMs = 145_000L + (songId % 7) * 11_000L,
                        uri = "content://media/external/audio/media/$songId",
                        artworkUri = "content://media/external/audio/albumart/${album.id}",
                        trackNumber = index + 1,
                        dateAddedEpochSec = 1_700_000_000L + songId * 3_600L,
                        folder = album.folder,
                    ),
                )
                songId++
            }
        }
    }

    private val allAlbums: List<Album> = albumSpecs.map { album ->
        Album(
            id = album.id,
            title = album.title,
            artist = album.artistName,
            artworkUri = "content://media/external/audio/albumart/${album.id}",
            songCount = album.songs.size,
            year = album.year,
        )
    }

    private val allArtists: List<Artist> = listOf(1L, 2L, 3L, 4L).map { artistId ->
        val specs = albumSpecs.filter { it.artistId == artistId }
        Artist(
            id = artistId,
            name = specs.first().artistName,
            albumCount = specs.size,
            songCount = allSongs.count { it.artistId == artistId },
        )
    }

    private val songsFlow = MutableStateFlow(allSongs)
    private val albumsFlow = MutableStateFlow(allAlbums)
    private val artistsFlow = MutableStateFlow(allArtists)
    private val scanStateFlow = MutableStateFlow(ScanState.IDLE)

    override val scanState: StateFlow<ScanState> = scanStateFlow.asStateFlow()

    override fun observeSongs(sort: SongSort): Flow<List<Song>> = songsFlow.map { songs ->
        when (sort) {
            SongSort.TITLE -> songs.sortedBy { it.title.normalized() }
            SongSort.ARTIST -> songs.sortedWith(compareBy({ it.artist.normalized() }, { it.title.normalized() }))
            SongSort.DATE_ADDED -> songs.sortedByDescending { it.dateAddedEpochSec }
        }
    }

    override fun observeAlbums(): Flow<List<Album>> =
        albumsFlow.map { albums -> albums.sortedBy { it.title.normalized() } }

    override fun observeAlbum(albumId: Long): Flow<Album?> =
        albumsFlow.map { albums -> albums.firstOrNull { it.id == albumId } }

    override fun observeAlbumSongs(albumId: Long): Flow<List<Song>> = songsFlow.map { songs ->
        songs.filter { it.albumId == albumId }
            .sortedWith(compareBy({ it.trackNumber ?: Int.MAX_VALUE }, { it.title.normalized() }))
    }

    override fun observeArtists(): Flow<List<Artist>> =
        artistsFlow.map { artists -> artists.sortedBy { it.name.normalized() } }

    override fun observeArtist(artistId: Long): Flow<Artist?> =
        artistsFlow.map { artists -> artists.firstOrNull { it.id == artistId } }

    override fun observeArtistAlbums(artistId: Long): Flow<List<Album>> = albumsFlow.map { albums ->
        albums.filter { album -> albumSpecs.any { it.id == album.id && it.artistId == artistId } }
            .sortedBy { it.title.normalized() }
    }

    override fun observeArtistSongs(artistId: Long): Flow<List<Song>> = songsFlow.map { songs ->
        songs.filter { it.artistId == artistId }.sortedBy { it.title.normalized() }
    }

    override fun observeFolders(): Flow<List<String>> =
        songsFlow.map { songs -> songs.map { it.folder }.distinct().sorted() }

    override suspend fun getSongsByIds(ids: List<Long>): List<Song> {
        val byId = allSongs.associateBy { it.id }
        return ids.mapNotNull(byId::get)
    }

    override suspend fun search(query: String): SearchResults {
        val term = query.normalized()
        if (term.isBlank()) return SearchResults(emptyList(), emptyList(), emptyList())
        return SearchResults(
            songs = allSongs.filter {
                it.title.normalized().contains(term) ||
                    it.artist.normalized().contains(term) ||
                    it.album.normalized().contains(term)
            },
            albums = allAlbums.filter {
                it.title.normalized().contains(term) || it.artist.normalized().contains(term)
            },
            artists = allArtists.filter { it.name.normalized().contains(term) },
        )
    }

    override suspend fun rescan() {
        scanStateFlow.value = ScanState.SCANNING
        scanStateFlow.value = ScanState.IDLE
    }

    private fun String.normalized(): String =
        Normalizer.normalize(this, Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")
            .lowercase()
            .trim()
}