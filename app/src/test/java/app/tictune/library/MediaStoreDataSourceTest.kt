package app.tictune.library

import android.Manifest
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Environment
import android.os.Looper
import android.provider.MediaStore
import app.cash.turbine.test
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import org.robolectric.shadows.ShadowMediaScannerConnection

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaStoreDataSourceTest {

    private lateinit var provider: FakeMediaProvider

    @Before
    fun setUp() {
        provider = FakeMediaProvider()
        ShadowContentResolver.registerProviderInternal(MediaStore.AUTHORITY, provider)
        ShadowMediaScannerConnection.reset()
    }

    @Test
    fun `sin permiso no devuelve canciones`() = runTest {
        val source = createSource()

        assertTrue(source.queryTracks().isEmpty())
    }

    @Test
    fun `sin permiso el flujo emite una lista vacia`() = runTest {
        val source = createSource()

        val tracks = withTimeout(5_000) { source.observeTracks().first() }

        assertTrue(tracks.isEmpty())
    }

    @Test
    fun `el flujo se reemite cuando MediaStore notifica un cambio`() = runTest {
        grantAudioPermission()
        provider.rows = listOf(songRow(id = 1))
        val source = createSource()

        source.observeTracks().test {
            advanceTimeBy(400)
            runCurrent()
            assertEquals(listOf(1L), awaitItem().map { it.song.id })

            provider.rows = listOf(songRow(id = 1), songRow(id = 2))
            RuntimeEnvironment.getApplication().contentResolver.notifyChange(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                null,
            )
            shadowOf(Looper.getMainLooper()).idle()
            advanceTimeBy(400)
            runCurrent()

            assertEquals(listOf(1L, 2L), awaitItem().map { it.song.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `rescan consulta MediaStore antes de terminar el escaneo y solo escanea audio`() = runTest {
        grantAudioPermission()
        provider.rows = listOf(songRow(id = 1))
        val songPath = createMusicFile("tema.mp3")
        createMusicFile("caratula.jpg")
        val source = createSource()

        source.observeTracks().test {
            advanceTimeBy(400)
            runCurrent()
            assertEquals(listOf(1L), awaitItem().map { it.song.id })

            provider.rows = listOf(songRow(id = 1), songRow(id = 2))
            val scanJob = launch { source.rescan() }
            advanceTimeBy(400)
            runCurrent()

            assertEquals(listOf(1L, 2L), awaitItem().map { it.song.id })
            assertTrue(scanJob.isActive)
            assertEquals(setOf(songPath), ShadowMediaScannerConnection.getSavedPaths())
            assertFalse(ShadowMediaScannerConnection.getSavedPaths().any { it.endsWith("caratula.jpg") })

            advanceTimeBy(30_000)
            runCurrent()
            scanJob.join()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun TestScope.createSource(): MediaStoreDataSource =
        MediaStoreDataSource(
            RuntimeEnvironment.getApplication(),
            UnconfinedTestDispatcher(testScheduler),
        )

    private fun grantAudioPermission() {
        shadowOf(RuntimeEnvironment.getApplication())
            .grantPermissions(Manifest.permission.READ_MEDIA_AUDIO)
    }

    @Suppress("DEPRECATION")
    private fun createMusicFile(name: String): String {
        val directory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
        directory.mkdirs()
        val file = File(directory, name)
        file.writeText("x")
        return file.absolutePath
    }

    private fun songRow(id: Long): Map<String, Any?> = mapOf(
        MediaStore.Audio.Media._ID to id,
        MediaStore.Audio.Media.IS_MUSIC to 1,
        MediaStore.Audio.Media.TITLE to "Canción $id",
        MediaStore.Audio.Media.ARTIST to "Artista",
        MediaStore.Audio.Media.ARTIST_ID to 1L,
        MediaStore.Audio.Media.ALBUM to "Álbum",
        MediaStore.Audio.Media.ALBUM_ID to 1L,
        MediaStore.Audio.Media.DURATION to 200_000L,
        MediaStore.Audio.Media.TRACK to null,
        MediaStore.Audio.Media.DATE_ADDED to 0L,
        MediaStore.Audio.Media.YEAR to 2020,
        MediaStore.Audio.Media.DATA to "/storage/emulated/0/Music/tema$id.mp3",
        MediaStore.Audio.Media.RELATIVE_PATH to "Music/",
    )

    private class FakeMediaProvider : ContentProvider() {

        var rows: List<Map<String, Any?>> = emptyList()

        override fun onCreate(): Boolean = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor? {
            val columns = projection ?: MediaStoreMapper.projection(34)
            val cursor = MatrixCursor(columns)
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

        override fun getType(uri: Uri): String? = null

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = 0
    }
}
