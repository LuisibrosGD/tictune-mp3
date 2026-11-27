package app.tictune.library

import android.database.Cursor
import android.os.Build
import android.provider.MediaStore
import app.tictune.core.model.Song

internal object MediaStoreMapper {

    const val MIN_DURATION_MS = 10_000L
    const val UNKNOWN_ARTIST = "Artista desconocido"
    const val UNKNOWN_ALBUM = "Álbum desconocido"
    const val UNTITLED = "Sin título"
    private const val TRACKS_PER_DISC = 1000

    val selection: String =
        "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= $MIN_DURATION_MS"

    fun projection(sdkInt: Int): Array<String> = buildList {
        add(MediaStore.Audio.Media._ID)
        add(MediaStore.Audio.Media.IS_MUSIC)
        add(MediaStore.Audio.Media.TITLE)
        add(MediaStore.Audio.Media.ARTIST)
        add(MediaStore.Audio.Media.ARTIST_ID)
        add(MediaStore.Audio.Media.ALBUM)
        add(MediaStore.Audio.Media.ALBUM_ID)
        add(MediaStore.Audio.Media.DURATION)
        add(MediaStore.Audio.Media.TRACK)
        add(MediaStore.Audio.Media.DATE_ADDED)
        add(MediaStore.Audio.Media.YEAR)
        add(MediaStore.Audio.Media.DATA)
        if (sdkInt >= Build.VERSION_CODES.Q) {
            add(MediaStore.Audio.Media.RELATIVE_PATH)
        }
    }.toTypedArray()

    fun read(cursor: Cursor, storageRoot: String): List<LibraryTrack> = buildList {
        while (cursor.moveToNext()) {
            readRow(cursor, storageRoot)?.let(::add)
        }
    }

    private fun readRow(cursor: Cursor, storageRoot: String): LibraryTrack? {
        val id = cursor.longOrNull(MediaStore.Audio.Media._ID) ?: return null
        val durationMs = cursor.longOrNull(MediaStore.Audio.Media.DURATION) ?: return null
        if (durationMs < MIN_DURATION_MS) return null
        if (cursor.intOrNull(MediaStore.Audio.Media.IS_MUSIC) == 0) return null

        val albumId = cursor.longOrNull(MediaStore.Audio.Media.ALBUM_ID) ?: 0L
        val artistId = cursor.longOrNull(MediaStore.Audio.Media.ARTIST_ID) ?: 0L
        val rawTrack = cursor.intOrNull(MediaStore.Audio.Media.TRACK)?.takeIf { it > 0 }
        val discNumber = rawTrack?.div(TRACKS_PER_DISC)?.takeIf { it > 0 }
        val trackNumber = rawTrack?.rem(TRACKS_PER_DISC)?.takeIf { it > 0 }

        return LibraryTrack(
            song = Song(
                id = id,
                title = cursor.textOrNull(MediaStore.Audio.Media.TITLE)
                    .orEmpty()
                    .trim()
                    .ifBlank { UNTITLED },
                artist = cursor.textOrNull(MediaStore.Audio.Media.ARTIST).cleanName(UNKNOWN_ARTIST),
                artistId = artistId,
                album = cursor.textOrNull(MediaStore.Audio.Media.ALBUM).cleanName(UNKNOWN_ALBUM),
                albumId = albumId,
                durationMs = durationMs,
                uri = "content://media/external/audio/media/$id",
                artworkUri = albumId.takeIf { it > 0 }?.let {
                    "content://media/external/audio/albumart/$it"
                },
                trackNumber = trackNumber,
                dateAddedEpochSec = cursor.longOrNull(MediaStore.Audio.Media.DATE_ADDED) ?: 0L,
                folder = folder(cursor, storageRoot),
            ),
            year = cursor.intOrNull(MediaStore.Audio.Media.YEAR)?.takeIf { it > 0 },
            discNumber = discNumber,
        )
    }

    private fun folder(cursor: Cursor, storageRoot: String): String {
        val relativePath = cursor.textOrNull(MediaStore.Audio.Media.RELATIVE_PATH)
        if (!relativePath.isNullOrBlank()) return normalizeFolder(relativePath)
        val data = cursor.textOrNull(MediaStore.Audio.Media.DATA) ?: return ""
        return relativeFolderFromData(data, storageRoot)
    }

    private fun relativeFolderFromData(data: String, storageRoot: String): String {
        val path = data.replace('\\', '/')
        val root = storageRoot.replace('\\', '/').trimEnd('/')
        val withoutRoot = when {
            root.isNotEmpty() && path.startsWith("$root/") -> path.removePrefix("$root/")
            path.startsWith("/storage/") ->
                path.removePrefix("/storage/").substringAfter('/', missingDelimiterValue = "")
            else -> path.trimStart('/')
        }
        return normalizeFolder(withoutRoot.substringBeforeLast('/', missingDelimiterValue = ""))
    }

    private fun normalizeFolder(folder: String): String {
        val clean = folder.replace('\\', '/').trim('/')
        return if (clean.isEmpty()) "" else "$clean/"
    }

    private fun String?.cleanName(fallback: String): String {
        val value = this?.trim()
        return if (value.isNullOrBlank() || value == MediaStore.UNKNOWN_STRING) fallback else value
    }

    private fun Cursor.textOrNull(column: String): String? {
        val index = getColumnIndex(column)
        return if (index < 0 || isNull(index)) null else getString(index)
    }

    private fun Cursor.longOrNull(column: String): Long? {
        val index = getColumnIndex(column)
        return if (index < 0 || isNull(index)) null else getLong(index)
    }

    private fun Cursor.intOrNull(column: String): Int? {
        val index = getColumnIndex(column)
        return if (index < 0 || isNull(index)) null else getInt(index)
    }
}
