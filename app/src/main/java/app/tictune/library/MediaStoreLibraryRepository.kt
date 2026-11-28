package app.tictune.library

import app.tictune.core.contract.LibraryRepository
import app.tictune.core.contract.SettingsRepository
import app.tictune.core.di.IoDispatcher
import app.tictune.core.model.Album
import app.tictune.core.model.Artist
import app.tictune.core.model.ScanState
import app.tictune.core.model.SearchResults
import app.tictune.core.model.Song
import app.tictune.core.model.SongSort
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class MediaStoreLibraryRepository @Inject constructor(
    private val dataSource: LibraryDataSource,
    private val settingsRepository: SettingsRepository,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : LibraryRepository {

    private val scanStateFlow = MutableStateFlow(ScanState.IDLE)
    override val scanState: StateFlow<ScanState> = scanStateFlow.asStateFlow()
    private val activeRescans = AtomicInteger(0)

    private val excludedFolders: Flow<Set<String>> =
        settingsRepository.settings.map { it.excludedFolders }.distinctUntilChanged()

    private fun visibleTracks(): Flow<List<LibraryTrack>> =
        combine(dataSource.observeTracks(), excludedFolders) { tracks, excluded ->
            if (excluded.isEmpty()) tracks else tracks.filterNot { it.song.folder in excluded }
        }

    override fun observeSongs(sort: SongSort): Flow<List<Song>> =
        visibleTracks()
            .map { tracks -> tracks.map { it.song }.sortedWith(songComparator(sort)) }
            .flowOn(ioDispatcher)

    override fun observeAlbums(): Flow<List<Album>> =
        visibleTracks()
            .map { albumsOf(it) }
            .flowOn(ioDispatcher)

    override fun observeAlbum(albumId: Long): Flow<Album?> =
        observeAlbums().map { albums -> albums.firstOrNull { it.id == albumId } }

    override fun observeAlbumSongs(albumId: Long): Flow<List<Song>> =
        visibleTracks()
            .map { tracks ->
                tracks.filter { it.song.albumId == albumId }
                    .sortedWith(
                        compareBy<LibraryTrack>(
                            { it.discNumber ?: 1 },
                            { it.song.trackNumber ?: Int.MAX_VALUE },
                            { it.song.title.searchKey() },
                            { it.song.title },
                        ),
                    )
                    .map { it.song }
            }
            .flowOn(ioDispatcher)

    override fun observeArtists(): Flow<List<Artist>> =
        visibleTracks()
            .map { artistsOf(it) }
            .flowOn(ioDispatcher)

    override fun observeArtist(artistId: Long): Flow<Artist?> =
        observeArtists().map { artists -> artists.firstOrNull { it.id == artistId } }

    override fun observeArtistAlbums(artistId: Long): Flow<List<Album>> =
        visibleTracks()
            .map { tracks -> albumsOf(tracks.filter { it.song.artistId == artistId }) }
            .flowOn(ioDispatcher)

    override fun observeArtistSongs(artistId: Long): Flow<List<Song>> =
        visibleTracks()
            .map { tracks ->
                tracks.map { it.song }
                    .filter { it.artistId == artistId }
                    .sortedWith(compareBy({ it.title.searchKey() }, { it.title }))
            }
            .flowOn(ioDispatcher)

    override fun observeFolders(): Flow<List<String>> =
        dataSource.observeTracks()
            .map { tracks ->
                tracks.map { it.song.folder }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .sorted()
            }
            .flowOn(ioDispatcher)

    override suspend fun getSongsByIds(ids: List<Long>): List<Song> {
        if (ids.isEmpty()) return emptyList()
        val excluded = excludedFolders.first()
        val songsById = dataSource.queryTracks()
            .filterNot { it.song.folder in excluded }
            .associate { it.song.id to it.song }
        return ids.mapNotNull(songsById::get)
    }

    override suspend fun search(query: String): SearchResults {
        val term = query.searchKey()
        if (term.isBlank()) return SearchResults(emptyList(), emptyList(), emptyList())
        val excluded = excludedFolders.first()
        val tracks = dataSource.queryTracks().filterNot { it.song.folder in excluded }
        val songs = tracks.map { it.song }
        return SearchResults(
            songs = songs.filter { song ->
                song.title.searchKey().contains(term) ||
                    song.artist.searchKey().contains(term) ||
                    song.album.searchKey().contains(term)
            }.sortedWith(songComparator(SongSort.TITLE)),
            albums = albumsOf(tracks).filter { album ->
                album.title.searchKey().contains(term) || album.artist.searchKey().contains(term)
            },
            artists = artistsOf(tracks).filter { it.name.searchKey().contains(term) },
        )
    }

    override suspend fun rescan() {
        activeRescans.incrementAndGet()
        scanStateFlow.value = ScanState.SCANNING
        try {
            dataSource.rescan()
        } finally {
            if (activeRescans.decrementAndGet() == 0) {
                scanStateFlow.value = ScanState.IDLE
            }
        }
    }

    private fun albumsOf(tracks: List<LibraryTrack>): List<Album> =
        tracks.groupBy { it.song.albumId }
            .map { (albumId, group) ->
                Album(
                    id = albumId,
                    title = group.first().song.album,
                    artist = group.first().song.artist,
                    artworkUri = albumId.takeIf { it > 0 }?.let {
                        "content://media/external/audio/albumart/$it"
                    },
                    songCount = group.size,
                    year = group.firstNotNullOfOrNull { it.year },
                )
            }
            .sortedWith(compareBy({ it.title.searchKey() }, { it.title }))

    private fun artistsOf(tracks: List<LibraryTrack>): List<Artist> =
        tracks.groupBy { it.song.artistId }
            .map { (artistId, group) ->
                Artist(
                    id = artistId,
                    name = group.first().song.artist,
                    albumCount = group.map { it.song.albumId }.distinct().size,
                    songCount = group.size,
                )
            }
            .sortedWith(compareBy({ it.name.searchKey() }, { it.name }))

    private fun songComparator(sort: SongSort): Comparator<Song> = when (sort) {
        SongSort.TITLE ->
            compareBy<Song> { it.title.searchKey() }.thenBy { it.title }
        SongSort.ARTIST ->
            compareBy<Song> { it.artist.searchKey() }
                .thenBy { it.title.searchKey() }
                .thenBy { it.title }
        SongSort.DATE_ADDED ->
            compareByDescending<Song> { it.dateAddedEpochSec }.thenBy { it.title.searchKey() }
    }
}
