package app.tictune.playlists

import androidx.room.Room
import app.cash.turbine.test
import app.tictune.core.contract.LibraryRepository
import app.tictune.core.model.Album
import app.tictune.core.model.Artist
import app.tictune.core.model.ScanState
import app.tictune.core.model.SearchResults
import app.tictune.core.model.Song
import app.tictune.core.model.SongSort
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomPlaylistRepositoryTest {

    private lateinit var database: TicTuneDatabase
    private lateinit var library: StubLibraryRepository
    private lateinit var clock: MutableClock
    private lateinit var repository: RoomPlaylistRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            TicTuneDatabase::class.java,
        ).allowMainThreadQueries().build()
        library = StubLibraryRepository(listOf(song(1, "Uno"), song(2, "Dos"), song(3, "Tres")))
        clock = MutableClock(1_000)
        repository = RoomPlaylistRepository(database.playlistDao(), library, clock)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `create recorta el nombre y devuelve el id`() = runTest {
        val playlistId = repository.create("  Favoritas  ")

        val playlist = repository.observePlaylist(playlistId).first()
        assertEquals("Favoritas", playlist?.name)
        assertEquals(0, playlist?.songCount)
        assertEquals(1_000L, playlist?.createdAtEpochMs)
        assertEquals(1_000L, playlist?.updatedAtEpochMs)
    }

    @Test
    fun `create y rename rechazan nombres en blanco`() = runTest {
        val createError = runCatching { repository.create("   ") }.exceptionOrNull()
        assertTrue(createError is IllegalArgumentException)

        val playlistId = repository.create("Válida")
        val renameError = runCatching { repository.rename(playlistId, "  ") }.exceptionOrNull()
        assertTrue(renameError is IllegalArgumentException)
        assertEquals("Válida", repository.observePlaylist(playlistId).first()?.name)
    }

    @Test
    fun `rename recorta el nombre y actualiza updatedAt`() = runTest {
        val playlistId = repository.create("Vieja")
        clock.now = 2_000

        repository.rename(playlistId, "  Nueva  ")

        val playlist = repository.observePlaylist(playlistId).first()
        assertEquals("Nueva", playlist?.name)
        assertEquals(1_000L, playlist?.createdAtEpochMs)
        assertEquals(2_000L, playlist?.updatedAtEpochMs)
    }

    @Test
    fun `delete elimina la playlist`() = runTest {
        val playlistId = repository.create("Borrar")

        repository.delete(playlistId)

        assertNull(repository.observePlaylist(playlistId).first())
        assertTrue(repository.observePlaylists().first().isEmpty())
    }

    @Test
    fun `observePlaylists ordena por actualizacion mas reciente`() = runTest {
        val first = repository.create("Primera")
        clock.now = 2_000
        val second = repository.create("Segunda")
        clock.now = 3_000
        repository.rename(first, "Primera renombrada")

        assertEquals(
            listOf(first, second),
            repository.observePlaylists().first().map { it.id },
        )
    }

    @Test
    fun `addSongs no duplica y refleja el total en songCount`() = runTest {
        val playlistId = repository.create("Playlist")

        assertEquals(2, repository.addSongs(playlistId, listOf(1, 2)))
        assertEquals(1, repository.addSongs(playlistId, listOf(2, 3)))
        assertEquals(0, repository.addSongs(playlistId, listOf(1)))

        assertEquals(3, repository.observePlaylist(playlistId).first()?.songCount)
    }

    @Test
    fun `observePlaylistSongs respeta el orden guardado`() = runTest {
        val playlistId = repository.create("Playlist")
        repository.addSongs(playlistId, listOf(3, 1))

        val songs = repository.observePlaylistSongs(playlistId).first()

        assertEquals(listOf("Tres", "Uno"), songs.map { it.title })
    }

    @Test
    fun `observePlaylistSongs omite canciones que ya no existen`() = runTest {
        val playlistId = repository.create("Playlist")
        repository.addSongs(playlistId, listOf(1, 999))

        val songs = repository.observePlaylistSongs(playlistId).first()

        assertEquals(listOf("Uno"), songs.map { it.title })
    }

    @Test
    fun `observePlaylistSongs omite canciones de carpetas excluidas`() = runTest {
        library.songs.value = listOf(song(1, "Uno"), song(2, "Dos", "Music/Excluida/"))
        library.excludedFolders += "Music/Excluida/"
        val playlistId = repository.create("Playlist")
        repository.addSongs(playlistId, listOf(1, 2))

        val songs = repository.observePlaylistSongs(playlistId).first()

        assertEquals(listOf("Uno"), songs.map { it.title })
    }

    @Test
    fun `observePlaylistSongs se reemite cuando desaparece una cancion del MediaStore`() = runTest {
        val playlistId = repository.create("Playlist")
        repository.addSongs(playlistId, listOf(1, 2))

        repository.observePlaylistSongs(playlistId).test {
            assertEquals(listOf("Uno", "Dos"), awaitItem().map { it.title })

            library.songs.value = listOf(song(1, "Uno"))

            assertEquals(listOf("Uno"), awaitItem().map { it.title })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `insertSong deshace un removeSong en la posicion original`() = runTest {
        val playlistId = repository.create("Playlist")
        repository.addSongs(playlistId, listOf(1, 2, 3))

        repository.removeSong(playlistId, songId = 2)
        assertEquals(listOf("Uno", "Tres"), repository.observePlaylistSongs(playlistId).first().map { it.title })

        repository.insertSong(playlistId, songId = 2, index = 1)

        assertEquals(
            listOf("Uno", "Dos", "Tres"),
            repository.observePlaylistSongs(playlistId).first().map { it.title },
        )
    }

    @Test
    fun `moveSong cambia el orden de la playlist`() = runTest {
        val playlistId = repository.create("Playlist")
        repository.addSongs(playlistId, listOf(1, 2, 3))

        repository.moveSong(playlistId, fromIndex = 0, toIndex = 2)

        assertEquals(
            listOf("Dos", "Tres", "Uno"),
            repository.observePlaylistSongs(playlistId).first().map { it.title },
        )
    }

    @Test
    fun `moveSong traduce los indices visibles con una cancion borrada`() = runTest {
        val playlistId = repository.create("Playlist")
        repository.addSongs(playlistId, listOf(999, 1, 2, 3))

        repository.moveSong(playlistId, fromIndex = 2, toIndex = 0)

        assertEquals(
            listOf("Tres", "Uno", "Dos"),
            repository.observePlaylistSongs(playlistId).first().map { it.title },
        )
        val stored = database.playlistDao().entries(playlistId)
        assertEquals(listOf(999L, 3L, 1L, 2L), stored.map { it.songId })
        assertEquals(listOf(0, 1, 2, 3), stored.map { it.position })
    }

    @Test
    fun `moveSong traduce los indices visibles con una carpeta excluida`() = runTest {
        library.songs.value = listOf(
            song(1, "Uno"),
            song(2, "Dos", "Music/Excluida/"),
            song(3, "Tres"),
        )
        library.excludedFolders += "Music/Excluida/"
        val playlistId = repository.create("Playlist")
        repository.addSongs(playlistId, listOf(1, 2, 3))

        repository.moveSong(playlistId, fromIndex = 1, toIndex = 0)

        assertEquals(
            listOf("Tres", "Uno"),
            repository.observePlaylistSongs(playlistId).first().map { it.title },
        )
        val stored = database.playlistDao().entries(playlistId)
        assertEquals(listOf(3L, 1L, 2L), stored.map { it.songId })
        assertEquals(listOf(0, 1, 2), stored.map { it.position })
    }

    @Test
    fun `insertSong deshace con una cancion borrada en medio`() = runTest {
        val playlistId = repository.create("Playlist")
        repository.addSongs(playlistId, listOf(999, 1, 2, 3))

        repository.removeSong(playlistId, songId = 3)
        assertEquals(
            listOf("Uno", "Dos"),
            repository.observePlaylistSongs(playlistId).first().map { it.title },
        )

        repository.insertSong(playlistId, songId = 3, index = 2)

        assertEquals(
            listOf("Uno", "Dos", "Tres"),
            repository.observePlaylistSongs(playlistId).first().map { it.title },
        )
        val stored = database.playlistDao().entries(playlistId)
        assertEquals(listOf(999L, 1L, 2L, 3L), stored.map { it.songId })
        assertEquals(listOf(0, 1, 2, 3), stored.map { it.position })
    }

    @Test
    fun `insertSong deshace con una cancion excluida en medio`() = runTest {
        library.songs.value = listOf(
            song(1, "Uno"),
            song(900, "Oculto", "Music/Excluida/"),
            song(2, "Dos"),
            song(3, "Tres"),
        )
        library.excludedFolders += "Music/Excluida/"
        val playlistId = repository.create("Playlist")
        repository.addSongs(playlistId, listOf(1, 900, 2, 3))

        repository.removeSong(playlistId, songId = 2)
        assertEquals(
            listOf("Uno", "Tres"),
            repository.observePlaylistSongs(playlistId).first().map { it.title },
        )

        repository.insertSong(playlistId, songId = 2, index = 1)

        assertEquals(
            listOf("Uno", "Dos", "Tres"),
            repository.observePlaylistSongs(playlistId).first().map { it.title },
        )
        val stored = database.playlistDao().entries(playlistId)
        assertEquals(listOf(1L, 900L, 2L, 3L), stored.map { it.songId })
    }

    @Test
    fun `insertSong con indice mayor que las visibles agrega al final`() = runTest {
        library.songs.value = listOf(
            song(1, "Uno"),
            song(900, "Oculto", "Music/Excluida/"),
            song(2, "Dos"),
            song(3, "Tres"),
        )
        library.excludedFolders += "Music/Excluida/"
        val playlistId = repository.create("Playlist")
        repository.addSongs(playlistId, listOf(1, 900, 2))

        repository.insertSong(playlistId, songId = 3, index = 99)

        assertEquals(
            listOf("Uno", "Dos", "Tres"),
            repository.observePlaylistSongs(playlistId).first().map { it.title },
        )
        assertEquals(
            listOf(1L, 900L, 2L, 3L),
            database.playlistDao().entries(playlistId).map { it.songId },
        )
    }

    @Test
    fun `moveSong con indices fuera de rango no cambia nada`() = runTest {
        val playlistId = repository.create("Playlist")
        repository.addSongs(playlistId, listOf(1, 2))
        clock.now = 5_000

        repository.moveSong(playlistId, fromIndex = 0, toIndex = 5)
        repository.moveSong(playlistId, fromIndex = -1, toIndex = 1)

        assertEquals(
            listOf("Uno", "Dos"),
            repository.observePlaylistSongs(playlistId).first().map { it.title },
        )
        assertEquals(1_000L, updatedAt(playlistId))
    }

    @Test
    fun `operar sobre una playlist inexistente no falla`() = runTest {
        assertEquals(0, repository.addSongs(999, listOf(1)))
        repository.insertSong(999, songId = 1, index = 0)
        repository.moveSong(999, fromIndex = 0, toIndex = 1)
        repository.removeSong(999, songId = 1)

        assertNull(repository.observePlaylist(999).first())
        assertTrue(repository.observePlaylistSongs(999).first().isEmpty())
    }

    @Test
    fun `cada modificacion actualiza updatedAt`() = runTest {
        val playlistId = repository.create("Playlist")
        assertEquals(1_000L, updatedAt(playlistId))

        clock.now = 2_000
        repository.addSongs(playlistId, listOf(1))
        assertEquals(2_000L, updatedAt(playlistId))

        clock.now = 3_000
        repository.insertSong(playlistId, songId = 2, index = 0)
        assertEquals(3_000L, updatedAt(playlistId))

        clock.now = 4_000
        repository.moveSong(playlistId, fromIndex = 0, toIndex = 1)
        assertEquals(4_000L, updatedAt(playlistId))

        clock.now = 5_000
        repository.removeSong(playlistId, songId = 1)
        assertEquals(5_000L, updatedAt(playlistId))

        clock.now = 6_000
        repository.rename(playlistId, "Renombrada")
        assertEquals(6_000L, updatedAt(playlistId))
    }

    private suspend fun updatedAt(playlistId: Long): Long? =
        repository.observePlaylist(playlistId).first()?.updatedAtEpochMs

    private fun song(id: Long, title: String, folder: String = "Music/"): Song = Song(
        id = id,
        title = title,
        artist = "Artista",
        artistId = 1,
        album = "Álbum",
        albumId = 1,
        durationMs = 200_000,
        uri = "content://media/external/audio/media/$id",
        artworkUri = null,
        trackNumber = 1,
        dateAddedEpochSec = 0,
        folder = folder,
    )
}

private class StubLibraryRepository(initialSongs: List<Song>) : LibraryRepository {

    val songs = MutableStateFlow(initialSongs)
    val excludedFolders = mutableSetOf<String>()

    override val scanState: StateFlow<ScanState> = MutableStateFlow(ScanState.IDLE)

    override fun observeSongs(sort: SongSort): Flow<List<Song>> =
        songs.map { list ->
            list.filterNot { it.folder in excludedFolders }.sortedBy { it.title }
        }

    override fun observeAlbums(): Flow<List<Album>> = flowOf(emptyList())

    override fun observeAlbum(albumId: Long): Flow<Album?> = flowOf(null)

    override fun observeAlbumSongs(albumId: Long): Flow<List<Song>> = flowOf(emptyList())

    override fun observeArtists(): Flow<List<Artist>> = flowOf(emptyList())

    override fun observeArtist(artistId: Long): Flow<Artist?> = flowOf(null)

    override fun observeArtistAlbums(artistId: Long): Flow<List<Album>> = flowOf(emptyList())

    override fun observeArtistSongs(artistId: Long): Flow<List<Song>> = flowOf(emptyList())

    override fun observeFolders(): Flow<List<String>> = flowOf(emptyList())

    override suspend fun getSongsByIds(ids: List<Long>): List<Song> {
        val songsById = songs.value
            .filterNot { it.folder in excludedFolders }
            .associateBy { it.id }
        return ids.mapNotNull { songsById[it] }
    }

    override suspend fun search(query: String): SearchResults =
        SearchResults(emptyList(), emptyList(), emptyList())

    override suspend fun rescan() = Unit
}

private class MutableClock(var now: Long) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = Instant.ofEpochMilli(now)
}
