package app.tictune.player

import android.os.Bundle
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import app.tictune.core.model.QueueEntry
import app.tictune.core.model.QueueSource
import app.tictune.core.model.Song
import app.tictune.core.model.SourceKind
import java.util.UUID

/**
 * Bidirectional mapper between domain [Song] / [QueueEntry] and Media3 [MediaItem].
 * Stores all [Song] fields and queue [QueueEntry.entryId] in [MediaMetadata.extras]
 * so entries survive MediaSession <-> MediaController Binder IPC without loss.
 */
object MediaItemMapper {

    private const val EXTRA_SONG_ID = "app.tictune.extra.SONG_ID"
    private const val EXTRA_TITLE = "app.tictune.extra.TITLE"
    private const val EXTRA_ARTIST = "app.tictune.extra.ARTIST"
    private const val EXTRA_ARTIST_ID = "app.tictune.extra.ARTIST_ID"
    private const val EXTRA_ALBUM = "app.tictune.extra.ALBUM"
    private const val EXTRA_ALBUM_ID = "app.tictune.extra.ALBUM_ID"
    private const val EXTRA_DURATION_MS = "app.tictune.extra.DURATION_MS"
    private const val EXTRA_URI = "app.tictune.extra.URI"
    private const val EXTRA_ARTWORK_URI = "app.tictune.extra.ARTWORK_URI"
    private const val EXTRA_TRACK_NUMBER = "app.tictune.extra.TRACK_NUMBER"
    private const val EXTRA_HAS_TRACK_NUMBER = "app.tictune.extra.HAS_TRACK_NUMBER"
    private const val EXTRA_DATE_ADDED_EPOCH_SEC = "app.tictune.extra.DATE_ADDED_EPOCH_SEC"
    private const val EXTRA_FOLDER = "app.tictune.extra.FOLDER"
    private const val EXTRA_SOURCE_KIND = "app.tictune.extra.SOURCE_KIND"
    private const val EXTRA_SOURCE_NAME = "app.tictune.extra.SOURCE_NAME"
    private const val EXTRA_ENTRY_ID = "app.tictune.extra.ENTRY_ID"

    fun toMediaItem(
        song: Song,
        entryId: String = UUID.randomUUID().toString(),
        source: QueueSource? = null,
    ): MediaItem {
        val extras = Bundle().apply {
            putLong(EXTRA_SONG_ID, song.id)
            putString(EXTRA_TITLE, song.title)
            putString(EXTRA_ARTIST, song.artist)
            putLong(EXTRA_ARTIST_ID, song.artistId)
            putString(EXTRA_ALBUM, song.album)
            putLong(EXTRA_ALBUM_ID, song.albumId)
            putLong(EXTRA_DURATION_MS, song.durationMs)
            putString(EXTRA_URI, song.uri)
            putString(EXTRA_ARTWORK_URI, song.artworkUri)
            putBoolean(EXTRA_HAS_TRACK_NUMBER, song.trackNumber != null)
            if (song.trackNumber != null) {
                putInt(EXTRA_TRACK_NUMBER, song.trackNumber)
            }
            putLong(EXTRA_DATE_ADDED_EPOCH_SEC, song.dateAddedEpochSec)
            putString(EXTRA_FOLDER, song.folder)
            putString(EXTRA_ENTRY_ID, entryId)
            if (source != null) {
                putString(EXTRA_SOURCE_KIND, source.kind.name)
                putString(EXTRA_SOURCE_NAME, source.name)
            }
        }

        val parsedUri = song.uri.toUri()
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .setArtworkUri(song.artworkUri?.toUri())
            .setTrackNumber(song.trackNumber)
            .setDurationMs(song.durationMs.takeIf { it >= 0L })
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(song.id.toString())
            .setUri(parsedUri)
            .setRequestMetadata(
                MediaItem.RequestMetadata.Builder()
                    .setMediaUri(parsedUri)
                    .build(),
            )
            .setMediaMetadata(metadata)
            .build()
    }

    fun toSong(mediaItem: MediaItem): Song? {
        val extras = mediaItem.mediaMetadata.extras ?: return null
        if (!extras.containsKey(EXTRA_SONG_ID)) return null
        val uri = extras.getString(EXTRA_URI)
            ?: mediaItem.localConfiguration?.uri?.toString()
            ?: mediaItem.requestMetadata.mediaUri?.toString()
            ?: return null

        val hasTrackNumber = extras.getBoolean(EXTRA_HAS_TRACK_NUMBER, false)
        val trackNumber = if (hasTrackNumber) extras.getInt(EXTRA_TRACK_NUMBER) else null

        return Song(
            id = extras.getLong(EXTRA_SONG_ID),
            title = extras.getString(EXTRA_TITLE) ?: mediaItem.mediaMetadata.title?.toString().orEmpty(),
            artist = extras.getString(EXTRA_ARTIST) ?: mediaItem.mediaMetadata.artist?.toString().orEmpty(),
            artistId = extras.getLong(EXTRA_ARTIST_ID),
            album = extras.getString(EXTRA_ALBUM) ?: mediaItem.mediaMetadata.albumTitle?.toString().orEmpty(),
            albumId = extras.getLong(EXTRA_ALBUM_ID),
            durationMs = extras.getLong(EXTRA_DURATION_MS),
            uri = uri,
            artworkUri = extras.getString(EXTRA_ARTWORK_URI),
            trackNumber = trackNumber,
            dateAddedEpochSec = extras.getLong(EXTRA_DATE_ADDED_EPOCH_SEC),
            folder = extras.getString(EXTRA_FOLDER).orEmpty(),
        )
    }

    fun toSource(mediaItem: MediaItem): QueueSource? {
        val extras = mediaItem.mediaMetadata.extras ?: return null
        val kind = SourceKind.entries.firstOrNull { it.name == extras.getString(EXTRA_SOURCE_KIND) }
            ?: return null
        return QueueSource(kind, extras.getString(EXTRA_SOURCE_NAME).orEmpty())
    }

    fun toQueueEntry(mediaItem: MediaItem): QueueEntry? {
        val song = toSong(mediaItem) ?: return null
        val entryId = mediaItem.mediaMetadata.extras?.getString(EXTRA_ENTRY_ID)
            ?: "${song.id}-${System.identityHashCode(mediaItem)}"
        return QueueEntry(entryId = entryId, song = song)
    }

    /**
     * Restores [MediaItem.localConfiguration] URI when receiving items from a MediaController
     * across [androidx.media3.session.MediaSession.Callback.onAddMediaItems].
     */
    fun resolvePlayableMediaItem(mediaItem: MediaItem): MediaItem {
        val resolvedUri = mediaItem.localConfiguration?.uri
            ?: mediaItem.requestMetadata.mediaUri
            ?: mediaItem.mediaMetadata.extras?.getString(EXTRA_URI)?.toUri()
            ?: return mediaItem
        return mediaItem.buildUpon()
            .setUri(resolvedUri)
            .build()
    }
}
