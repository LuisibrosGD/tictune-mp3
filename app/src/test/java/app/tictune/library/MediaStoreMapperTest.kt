package app.tictune.library

import android.database.MatrixCursor
import android.provider.MediaStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaStoreMapperTest {

    @Test
    fun `mapea una fila completa de MediaStore`() {
        val tracks = read(songRow())

        assertEquals(1, tracks.size)
        val track = tracks.single()
        val song = track.song
        assertEquals(42L, song.id)
        assertEquals("Canción de prueba", song.title)
        assertEquals("Lucía Mar", song.artist)
        assertEquals(7L, song.artistId)
        assertEquals("Costa Verde", song.album)
        assertEquals(101L, song.albumId)
        assertEquals(245_000L, song.durationMs)
        assertEquals("content://media/external/audio/media/42", song.uri)
        assertEquals("content://media/external/audio/media/42/albumart", song.artworkUri)
        assertEquals(3, song.trackNumber)
        assertNull(track.discNumber)
        assertEquals(1_700_000_000L, song.dateAddedEpochSec)
        assertEquals("Music/Rock/", song.folder)
        assertEquals(2019, track.year)
    }

    @Test
    fun `dos canciones del mismo albumId no comparten la URI de la caratula`() {
        val songs = read(
            songRow(id = 1, album = "Download", albumId = 101),
            songRow(id = 2, album = "Download", albumId = 101),
        ).map { it.song }

        assertNotEquals(songs[0].artworkUri, songs[1].artworkUri)
    }

    @Test
    fun `separa disco y pista del numero TRACK de MediaStore`() {
        val tracks = read(
            songRow(id = 1, track = 1003),
            songRow(id = 2, track = 2001),
            songRow(id = 3, track = 7),
            songRow(id = 4, track = null),
            songRow(id = 5, track = 1000),
        )

        assertEquals(3, tracks[0].song.trackNumber)
        assertEquals(1, tracks[0].discNumber)

        assertEquals(1, tracks[1].song.trackNumber)
        assertEquals(2, tracks[1].discNumber)

        assertEquals(7, tracks[2].song.trackNumber)
        assertNull(tracks[2].discNumber)

        assertNull(tracks[3].song.trackNumber)
        assertNull(tracks[3].discNumber)

        assertNull(tracks[4].song.trackNumber)
        assertEquals(1, tracks[4].discNumber)
    }

    @Test
    fun `descarta filas que no son musica o duran menos de diez segundos`() {
        val tracks = read(
            songRow(id = 1, isMusic = 1, duration = 10_000),
            songRow(id = 2, isMusic = 1, duration = 9_999),
            songRow(id = 3, isMusic = 0, duration = 300_000),
        )

        assertEquals(listOf(1L), tracks.map { it.song.id })
    }

    @Test
    fun `descarta filas sin id o sin duracion`() {
        val tracks = read(
            songRow(id = null),
            songRow(duration = null),
        )

        assertTrue(tracks.isEmpty())
    }

    @Test
    fun `usa textos por defecto cuando MediaStore trae unknown o nulos`() {
        val track = read(
            songRow(
                title = "   ",
                artist = MediaStore.UNKNOWN_STRING,
                artistId = null,
                album = null,
                albumId = null,
                track = 0,
                year = 0,
                dateAdded = null,
            ),
        ).single()

        assertEquals(MediaStoreMapper.UNTITLED, track.song.title)
        assertEquals(MediaStoreMapper.UNKNOWN_ARTIST, track.song.artist)
        assertEquals(0L, track.song.artistId)
        assertEquals(MediaStoreMapper.UNKNOWN_ALBUM, track.song.album)
        assertEquals(0L, track.song.albumId)
        assertEquals("content://media/external/audio/media/42/albumart", track.song.artworkUri)
        assertNull(track.song.trackNumber)
        assertNull(track.year)
        assertEquals(0L, track.song.dateAddedEpochSec)
    }

    @Test
    fun `deriva la carpeta de RELATIVE_PATH en API 29 o posterior`() {
        assertEquals("Music/Rock/", folderOf(relativePath = "Music/Rock/", data = null))
        assertEquals("Music/Rock/", folderOf(relativePath = "Music/Rock", data = null))
        assertEquals("Music/Rock/", folderOf(relativePath = "/Music/Rock/", data = null))
    }

    @Test
    fun `deriva la carpeta de DATA en API 28 o anterior`() {
        assertEquals(
            "Music/Rock/",
            folderOf(
                relativePath = null,
                data = "/storage/emulated/0/Music/Rock/tema.mp3",
                sdk = 28,
            ),
        )
        assertEquals(
            "Music/",
            folderOf(
                relativePath = null,
                data = "/storage/1234-5678/Music/tema.mp3",
                sdk = 28,
            ),
        )
        assertEquals(
            "",
            folderOf(
                relativePath = null,
                data = "/storage/emulated/0/tema.mp3",
                sdk = 28,
            ),
        )
    }

    @Test
    fun `prefiere RELATIVE_PATH sobre DATA cuando existen las dos`() {
        val folder = folderOf(
            relativePath = "Music/Preferida/",
            data = "/storage/emulated/0/Music/Otra/tema.mp3",
        )

        assertEquals("Music/Preferida/", folder)
    }

    @Test
    fun `sin carpeta conocida devuelve cadena vacia`() {
        assertEquals("", folderOf(relativePath = null, data = null))
    }

    @Test
    fun `la proyeccion de API 28 no pide RELATIVE_PATH`() {
        assertFalse(MediaStoreMapper.projection(28).contains(MediaStore.Audio.Media.RELATIVE_PATH))
        assertTrue(MediaStoreMapper.projection(29).contains(MediaStore.Audio.Media.RELATIVE_PATH))
    }

    private fun folderOf(relativePath: String?, data: String?, sdk: Int = 34): String =
        readRows(sdk, songRow(relativePath = relativePath, data = data)).single().song.folder

    private fun read(vararg rows: Map<String, Any?>): List<LibraryTrack> =
        readRows(34, *rows)

    private fun readRows(sdk: Int, vararg rows: Map<String, Any?>): List<LibraryTrack> =
        cursorForSdk(sdk, *rows).use { MediaStoreMapper.read(it, STORAGE_ROOT) }

    private fun cursorForSdk(sdk: Int, vararg rows: Map<String, Any?>): MatrixCursor {
        val cursor = MatrixCursor(MediaStoreMapper.projection(sdk))
        rows.forEach { values ->
            val row = arrayOfNulls<Any?>(cursor.columnCount)
            values.forEach { (column, value) ->
                val index = cursor.getColumnIndex(column)
                if (index >= 0) row[index] = value
            }
            cursor.addRow(row)
        }
        return cursor
    }

    private fun songRow(
        id: Long? = 42,
        isMusic: Int? = 1,
        title: String? = "Canción de prueba",
        artist: String? = "Lucía Mar",
        artistId: Long? = 7,
        album: String? = "Costa Verde",
        albumId: Long? = 101,
        duration: Long? = 245_000,
        track: Int? = 3,
        dateAdded: Long? = 1_700_000_000,
        year: Int? = 2019,
        data: String? = "/storage/emulated/0/Music/Rock/tema.mp3",
        relativePath: String? = "Music/Rock/",
    ): Map<String, Any?> = mapOf(
        MediaStore.Audio.Media._ID to id,
        MediaStore.Audio.Media.IS_MUSIC to isMusic,
        MediaStore.Audio.Media.TITLE to title,
        MediaStore.Audio.Media.ARTIST to artist,
        MediaStore.Audio.Media.ARTIST_ID to artistId,
        MediaStore.Audio.Media.ALBUM to album,
        MediaStore.Audio.Media.ALBUM_ID to albumId,
        MediaStore.Audio.Media.DURATION to duration,
        MediaStore.Audio.Media.TRACK to track,
        MediaStore.Audio.Media.DATE_ADDED to dateAdded,
        MediaStore.Audio.Media.YEAR to year,
        MediaStore.Audio.Media.DATA to data,
        MediaStore.Audio.Media.RELATIVE_PATH to relativePath,
    )

    private companion object {
        const val STORAGE_ROOT = "/storage/emulated/0"
    }
}
