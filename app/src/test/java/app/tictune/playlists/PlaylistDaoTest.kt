package app.tictune.playlists

import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlaylistDaoTest {

    private lateinit var database: TicTuneDatabase
    private lateinit var dao: PlaylistDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            TicTuneDatabase::class.java,
        ).allowMainThreadQueries().build()
        dao = database.playlistDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `addSongs agrega al final sin duplicados y devuelve cuantas agrego`() = runTest {
        val playlistId = createPlaylist()

        val added = dao.addSongs(playlistId, listOf(11, 12, 11), updatedAt = 2_000)

        assertEquals(2, added)
        assertEquals(listOf(11L, 12L), songIds(playlistId))
        assertEquals(listOf(0, 1), positions(playlistId))
        assertEquals(1, dao.addSongs(playlistId, listOf(12, 13), updatedAt = 3_000))
        assertEquals(listOf(11L, 12L, 13L), songIds(playlistId))
        assertEquals(listOf(0, 1, 2), positions(playlistId))
    }

    @Test
    fun `addSongs no falla si la playlist no existe`() = runTest {
        assertEquals(0, dao.addSongs(playlistId = 999, songIds = listOf(11), updatedAt = 1_000))
    }

    @Test
    fun `insertSong coloca antes de la cancion ancla y renumera`() = runTest {
        val playlistId = createPlaylist()
        dao.addSongs(playlistId, listOf(11, 12, 13), updatedAt = 2_000)

        dao.insertSong(
            playlistId = playlistId,
            songId = 99,
            beforeSongId = 12,
            afterSongId = null,
            updatedAt = 3_000,
        )

        assertEquals(listOf(11L, 99L, 12L, 13L), songIds(playlistId))
        assertEquals(listOf(0, 1, 2, 3), positions(playlistId))
    }

    @Test
    fun `insertSong inserta despues del ancla con afterSongId`() = runTest {
        val playlistId = createPlaylist()
        dao.addSongs(playlistId, listOf(11, 12), updatedAt = 2_000)

        dao.insertSong(
            playlistId = playlistId,
            songId = 99,
            beforeSongId = null,
            afterSongId = 11,
            updatedAt = 3_000,
        )

        assertEquals(listOf(11L, 99L, 12L), songIds(playlistId))
        assertEquals(listOf(0, 1, 2), positions(playlistId))
    }

    @Test
    fun `insertSong sin ancla agrega al final y no duplica`() = runTest {
        val playlistId = createPlaylist()
        dao.addSongs(playlistId, listOf(11, 12), updatedAt = 2_000)

        dao.insertSong(playlistId, songId = 99, beforeSongId = null, afterSongId = null, updatedAt = 3_000)
        assertEquals(listOf(11L, 12L, 99L), songIds(playlistId))

        dao.insertSong(playlistId, songId = 11, beforeSongId = null, afterSongId = null, updatedAt = 4_000)
        assertEquals(listOf(11L, 12L, 99L), songIds(playlistId))
        assertEquals(3_000L, playlist(playlistId).updatedAt)
    }

    @Test
    fun `insertSong con un ancla inexistente agrega al final`() = runTest {
        val playlistId = createPlaylist()
        dao.addSongs(playlistId, listOf(11), updatedAt = 2_000)

        dao.insertSong(playlistId, songId = 99, beforeSongId = 555, afterSongId = null, updatedAt = 3_000)
        dao.insertSong(playlistId, songId = 98, beforeSongId = null, afterSongId = 555, updatedAt = 4_000)

        assertEquals(listOf(11L, 99L, 98L), songIds(playlistId))
        assertEquals(listOf(0, 1, 2), positions(playlistId))
    }

    @Test
    fun `insertSong no falla si la playlist no existe`() = runTest {
        dao.insertSong(playlistId = 999, songId = 11, beforeSongId = null, afterSongId = null, updatedAt = 1_000)

        assertTrue(dao.entries(999).isEmpty())
    }

    @Test
    fun `removeSong compacta las posiciones`() = runTest {
        val playlistId = createPlaylist()
        dao.addSongs(playlistId, listOf(11, 12, 13), updatedAt = 2_000)

        dao.removeSong(playlistId, songId = 12, updatedAt = 3_000)

        assertEquals(listOf(11L, 13L), songIds(playlistId))
        assertEquals(listOf(0, 1), positions(playlistId))
        dao.removeSong(playlistId, songId = 999, updatedAt = 4_000)
        assertEquals(3_000L, playlist(playlistId).updatedAt)
    }

    @Test
    fun `moveSong mueve por cancion y deja posiciones contiguas`() = runTest {
        val playlistId = createPlaylist()
        dao.addSongs(playlistId, listOf(11, 12, 13), updatedAt = 2_000)

        dao.moveSong(playlistId, movedSongId = 11, destinationSongId = 13, updatedAt = 3_000)

        assertEquals(listOf(12L, 13L, 11L), songIds(playlistId))
        assertEquals(listOf(0, 1, 2), positions(playlistId))

        dao.moveSong(playlistId, movedSongId = 11, destinationSongId = 12, updatedAt = 4_000)
        assertEquals(listOf(11L, 12L, 13L), songIds(playlistId))
        assertEquals(listOf(0, 1, 2), positions(playlistId))
    }

    @Test
    fun `moveSong conserva las entradas ocultas en sus posiciones`() = runTest {
        val playlistId = createPlaylist()
        dao.addSongs(playlistId, listOf(999, 11, 12, 13), updatedAt = 2_000)

        dao.moveSong(playlistId, movedSongId = 13, destinationSongId = 11, updatedAt = 3_000)

        assertEquals(listOf(999L, 13L, 11L, 12L), songIds(playlistId))
        assertEquals(listOf(0, 1, 2, 3), positions(playlistId))
    }

    @Test
    fun `moveSong sin canciones validas no cambia nada`() = runTest {
        val playlistId = createPlaylist()
        dao.addSongs(playlistId, listOf(11, 12), updatedAt = 2_000)

        dao.moveSong(playlistId, movedSongId = 11, destinationSongId = 999, updatedAt = 3_000)
        dao.moveSong(playlistId, movedSongId = 999, destinationSongId = 12, updatedAt = 4_000)
        dao.moveSong(playlistId, movedSongId = 12, destinationSongId = 12, updatedAt = 5_000)

        assertEquals(listOf(11L, 12L), songIds(playlistId))
        assertEquals(2_000L, playlist(playlistId).updatedAt)
    }

    @Test
    fun `borrar una playlist borra sus entradas en cascada`() = runTest {
        val playlistId = createPlaylist()
        dao.addSongs(playlistId, listOf(11, 12, 13), updatedAt = 2_000)

        dao.deletePlaylist(playlistId)

        assertTrue(dao.entries(playlistId).isEmpty())
        assertTrue(dao.observePlaylists().first().isEmpty())
    }

    @Test
    fun `cada modificacion actualiza updatedAt`() = runTest {
        val playlistId = createPlaylist(now = 1_000)
        assertEquals(1_000L, playlist(playlistId).updatedAt)

        dao.addSongs(playlistId, listOf(11, 12), updatedAt = 2_000)
        assertEquals(2_000L, playlist(playlistId).updatedAt)

        dao.insertSong(playlistId, songId = 13, beforeSongId = 11, afterSongId = null, updatedAt = 3_000)
        assertEquals(3_000L, playlist(playlistId).updatedAt)

        dao.moveSong(playlistId, movedSongId = 13, destinationSongId = 12, updatedAt = 4_000)
        assertEquals(4_000L, playlist(playlistId).updatedAt)

        dao.removeSong(playlistId, songId = 11, updatedAt = 5_000)
        assertEquals(5_000L, playlist(playlistId).updatedAt)

        dao.renamePlaylist(playlistId, "Nuevo nombre", updatedAt = 6_000)
        assertEquals(6_000L, playlist(playlistId).updatedAt)
    }

    @Test
    fun `agregar solo canciones repetidas no toca updatedAt`() = runTest {
        val playlistId = createPlaylist(now = 1_000)
        dao.addSongs(playlistId, listOf(11), updatedAt = 2_000)

        assertEquals(0, dao.addSongs(playlistId, listOf(11, 11), updatedAt = 3_000))

        assertEquals(2_000L, playlist(playlistId).updatedAt)
    }

    private suspend fun createPlaylist(now: Long = 1_000): Long =
        dao.insertPlaylist(PlaylistEntity(name = "Playlist", createdAt = now, updatedAt = now))

    private suspend fun playlist(playlistId: Long): PlaylistWithCount =
        dao.observePlaylists().first().first { it.id == playlistId }

    private suspend fun songIds(playlistId: Long): List<Long> =
        dao.entries(playlistId).map { it.songId }

    private suspend fun positions(playlistId: Long): List<Int> =
        dao.entries(playlistId).map { it.position }
}
