package app.tictune.library

import app.cash.turbine.test
import app.tictune.core.fake.FakeSettingsRepository
import app.tictune.core.model.AppSettings
import app.tictune.core.model.ScanState
import app.tictune.core.model.Song
import app.tictune.core.model.SongSort
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MediaStoreLibraryRepositoryTest {

    @Test
    fun `observeSongs ordena por titulo sin distinguir tildes`() = runTest {
        val (repository, _, _) = createRepository()

        val songs = repository.observeSongs(SongSort.TITLE).first()

        assertEquals(
            listOf("Árbol de invierno", "banana split", "Canción", "Cebra"),
            songs.map { it.title },
        )
    }

    @Test
    fun `observeSongs ordena por artista y por fecha de alta`() = runTest {
        val (repository, _, _) = createRepository()

        assertEquals(
            listOf("banana split", "Árbol de invierno", "Cebra", "Canción"),
            repository.observeSongs(SongSort.ARTIST).first().map { it.title },
        )
        assertEquals(
            listOf("Canción", "Cebra", "banana split", "Árbol de invierno"),
            repository.observeSongs(SongSort.DATE_ADDED).first().map { it.title },
        )
    }

    @Test
    fun `observeAlbums agrupa por album y cuenta sus canciones`() = runTest {
        val (repository, _, _) = createRepository()

        val albums = repository.observeAlbums().first()

        assertEquals(listOf("Costa Verde", "Marea Baja", "Rutas del Sur"), albums.map { it.title })
        val costaVerde = albums.first { it.id == 101L }
        assertEquals("Lucía Mar", costaVerde.artist)
        assertEquals(2, costaVerde.songCount)
        assertEquals(2019, costaVerde.year)
        assertEquals("content://media/external/audio/albumart/101", costaVerde.artworkUri)
        assertNull(albums.first { it.id == 104L }.year)
    }

    @Test
    fun `un album sin id de MediaStore no tiene caratula`() = runTest {
        val sinAlbum = track(
            id = 1,
            title = "Suelta",
            artist = "Trío",
            artistId = 3,
            album = "Álbum desconocido",
            albumId = 0,
            folder = "Music/",
            trackNumber = null,
            dateAdded = 0,
            year = null,
        )
        val (repository, _, _) = createRepository(tracks = listOf(sinAlbum))

        assertNull(repository.observeAlbums().first().single().artworkUri)
    }

    @Test
    fun `observeAlbum devuelve un album o null`() = runTest {
        val (repository, _, _) = createRepository()

        assertEquals("Costa Verde", repository.observeAlbum(101).first()?.title)
        assertNull(repository.observeAlbum(999).first())
    }

    @Test
    fun `observeAlbumSongs ordena por numero de pista y luego titulo`() = runTest {
        val (repository, _, _) = createRepository()

        val songs = repository.observeAlbumSongs(101).first()

        assertEquals(listOf("Cebra", "Árbol de invierno"), songs.map { it.title })
    }

    @Test
    fun `observeAlbumSongs ordena por disco, pista y titulo`() = runTest {
        val discTracks = listOf(
            track(
                id = 1,
                title = "Disco dos, pista uno",
                artist = "Banda",
                artistId = 1,
                album = "Doble",
                albumId = 200,
                folder = "Music/Doble/",
                trackNumber = 1,
                dateAdded = 0,
                year = 2020,
                discNumber = 2,
            ),
            track(
                id = 2,
                title = "Disco uno, pista dos",
                artist = "Banda",
                artistId = 1,
                album = "Doble",
                albumId = 200,
                folder = "Music/Doble/",
                trackNumber = 2,
                dateAdded = 0,
                year = 2020,
                discNumber = 1,
            ),
            track(
                id = 3,
                title = "Disco uno, pista uno",
                artist = "Banda",
                artistId = 1,
                album = "Doble",
                albumId = 200,
                folder = "Music/Doble/",
                trackNumber = 1,
                dateAdded = 0,
                year = 2020,
                discNumber = 1,
            ),
            track(
                id = 4,
                title = "Sin disco, pista cinco",
                artist = "Banda",
                artistId = 1,
                album = "Doble",
                albumId = 200,
                folder = "Music/Doble/",
                trackNumber = 5,
                dateAdded = 0,
                year = 2020,
                discNumber = null,
            ),
        )
        val (repository, _, _) = createRepository(tracks = discTracks)

        assertEquals(
            listOf(
                "Disco uno, pista uno",
                "Disco uno, pista dos",
                "Sin disco, pista cinco",
                "Disco dos, pista uno",
            ),
            repository.observeAlbumSongs(200).first().map { it.title },
        )
    }

    @Test
    fun `observeArtists agrupa y ordena por nombre`() = runTest {
        val (repository, _, _) = createRepository()

        val artists = repository.observeArtists().first()

        assertEquals(listOf("Los Andes", "Lucía Mar", "Trío"), artists.map { it.name })
        val lucia = artists.first { it.id == 1L }
        assertEquals(2, lucia.songCount)
        assertEquals(1, lucia.albumCount)
    }

    @Test
    fun `observeArtist devuelve un artista o null`() = runTest {
        val (repository, _, _) = createRepository()

        assertEquals("Los Andes", repository.observeArtist(2).first()?.name)
        assertNull(repository.observeArtist(999).first())
    }

    @Test
    fun `observeArtistAlbums y observeArtistSongs se limitan al artista`() = runTest {
        val (repository, _, _) = createRepository()

        assertEquals(
            listOf("Costa Verde"),
            repository.observeArtistAlbums(1).first().map { it.title },
        )
        assertEquals(
            listOf("Árbol de invierno", "Cebra"),
            repository.observeArtistSongs(1).first().map { it.title },
        )
    }

    @Test
    fun `observeFolders lista todas las carpetas incluidas las excluidas`() = runTest {
        val (repository, _, _) = createRepository(excluded = setOf("Music/Rock/"))

        assertEquals(
            listOf("Music/Jazz/", "Music/Podcasts/", "Music/Rock/"),
            repository.observeFolders().first(),
        )
    }

    @Test
    fun `las carpetas excluidas filtran canciones albumes artistas y busqueda`() = runTest {
        val (repository, _, _) = createRepository(excluded = setOf("Music/Podcasts/"))

        val songs = repository.observeSongs(SongSort.TITLE).first()
        assertFalse(songs.any { it.folder == "Music/Podcasts/" })
        assertFalse(repository.observeAlbums().first().any { it.title == "Rutas del Sur" })
        assertFalse(repository.observeArtists().first().any { it.name == "Los Andes" })
        assertTrue(repository.search("sur").isEmpty)
    }

    @Test
    fun `los flujos se reemiten al cambiar las carpetas excluidas`() = runTest {
        val (repository, _, settings) = createRepository()

        repository.observeSongs(SongSort.TITLE).test {
            assertEquals(4, awaitItem().size)

            settings.setExcludedFolders(setOf("Music/Rock/"))

            assertEquals(listOf("banana split", "Canción"), awaitItem().map { it.title })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `search ignora mayusculas y tildes en titulo artista y album`() = runTest {
        val (repository, _, _) = createRepository()

        assertEquals(listOf(4L), repository.search("cancion").songs.map { it.id })
        assertEquals(listOf(1L, 3L), repository.search("LUCIA").songs.map { it.id })
        assertEquals(listOf("Lucía Mar"), repository.search("LUCIA").artists.map { it.name })
        assertEquals(listOf("Costa Verde"), repository.search("costa").albums.map { it.title })
        assertEquals(listOf(1L, 3L), repository.search("costa").songs.map { it.id })
        assertEquals(listOf("Los Andes"), repository.search("andes").artists.map { it.name })
    }

    @Test
    fun `search con texto en blanco devuelve resultados vacios`() = runTest {
        val (repository, _, _) = createRepository()

        assertTrue(repository.search("").isEmpty)
        assertTrue(repository.search("    ").isEmpty)
    }

    @Test
    fun `getSongsByIds mantiene el orden y omite ids inexistentes`() = runTest {
        val (repository, _, _) = createRepository()

        val songs = repository.getSongsByIds(listOf(3, 999, 1))

        assertEquals(listOf(3L, 1L), songs.map { it.id })
        assertTrue(repository.getSongsByIds(emptyList()).isEmpty())
    }

    @Test
    fun `getSongsByIds omite canciones de carpetas excluidas`() = runTest {
        val (repository, _, _) = createRepository(excluded = setOf("Music/Rock/"))

        val songs = repository.getSongsByIds(listOf(1, 4))

        assertEquals(listOf(4L), songs.map { it.id })
    }

    @Test
    fun `rescan publica SCANNING mientras dura y vuelve a IDLE`() = runTest {
        val (repository, dataSource, _) = createRepository()

        assertEquals(ScanState.IDLE, repository.scanState.value)
        val job = launch { repository.rescan() }
        runCurrent()

        assertEquals(ScanState.SCANNING, repository.scanState.value)
        assertEquals(1, dataSource.rescanGates.size)

        dataSource.rescanGates.single().complete(Unit)
        job.join()

        assertEquals(ScanState.IDLE, repository.scanState.value)
        assertEquals(1, dataSource.rescanCalls)
    }

    @Test
    fun `dos rescans simultaneos mantienen SCANNING hasta que terminan los dos`() = runTest {
        val (repository, dataSource, _) = createRepository()

        val first = launch { repository.rescan() }
        val second = launch { repository.rescan() }
        runCurrent()

        assertEquals(2, dataSource.rescanGates.size)
        assertEquals(ScanState.SCANNING, repository.scanState.value)

        dataSource.rescanGates[0].complete(Unit)
        runCurrent()
        assertFalse(first.isActive)
        assertEquals(ScanState.SCANNING, repository.scanState.value)

        dataSource.rescanGates[1].complete(Unit)
        second.join()
        assertEquals(ScanState.IDLE, repository.scanState.value)
    }

    private fun TestScope.createRepository(
        excluded: Set<String> = emptySet(),
        tracks: List<LibraryTrack> = defaultTracks,
    ): Triple<MediaStoreLibraryRepository, FakeLibraryDataSource, FakeSettingsRepository> {
        val dataSource = FakeLibraryDataSource(tracks)
        val settings = FakeSettingsRepository(AppSettings(excludedFolders = excluded))
        val repository = MediaStoreLibraryRepository(
            dataSource = dataSource,
            settingsRepository = settings,
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
        )
        return Triple(repository, dataSource, settings)
    }

    private class FakeLibraryDataSource(initial: List<LibraryTrack>) : LibraryDataSource {
        val tracks = MutableStateFlow(initial)
        var rescanCalls = 0
        val rescanGates = mutableListOf<CompletableDeferred<Unit>>()

        override fun observeTracks(): Flow<List<LibraryTrack>> = tracks

        override suspend fun queryTracks(): List<LibraryTrack> = tracks.value

        override suspend fun rescan() {
            rescanCalls++
            val gate = CompletableDeferred<Unit>()
            rescanGates += gate
            gate.await()
        }
    }
}

private val defaultTracks = listOf(
    track(
        id = 1,
        title = "Árbol de invierno",
        artist = "Lucía Mar",
        artistId = 1,
        album = "Costa Verde",
        albumId = 101,
        folder = "Music/Rock/",
        trackNumber = 2,
        dateAdded = 100,
        year = 2019,
    ),
    track(
        id = 2,
        title = "banana split",
        artist = "Los Andes",
        artistId = 2,
        album = "Rutas del Sur",
        albumId = 102,
        folder = "Music/Podcasts/",
        trackNumber = 1,
        dateAdded = 200,
        year = 2021,
    ),
    track(
        id = 3,
        title = "Cebra",
        artist = "Lucía Mar",
        artistId = 1,
        album = "Costa Verde",
        albumId = 101,
        folder = "Music/Rock/",
        trackNumber = 1,
        dateAdded = 300,
        year = 2019,
    ),
    track(
        id = 4,
        title = "Canción",
        artist = "Trío",
        artistId = 3,
        album = "Marea Baja",
        albumId = 104,
        folder = "Music/Jazz/",
        trackNumber = null,
        dateAdded = 400,
        year = null,
    ),
)

private fun track(
    id: Long,
    title: String,
    artist: String,
    artistId: Long,
    album: String,
    albumId: Long,
    folder: String,
    trackNumber: Int?,
    dateAdded: Long,
    year: Int?,
    discNumber: Int? = null,
): LibraryTrack = LibraryTrack(
    song = Song(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        durationMs = 200_000,
        uri = "content://media/external/audio/media/$id",
        artworkUri = "content://media/external/audio/media/$id/albumart",
        trackNumber = trackNumber,
        dateAddedEpochSec = dateAdded,
        folder = folder,
    ),
    year = year,
    discNumber = discNumber,
)
