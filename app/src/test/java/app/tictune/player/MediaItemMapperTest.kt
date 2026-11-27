package app.tictune.player

import app.tictune.core.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaItemMapperTest {

    private val sampleSong = Song(
        id = 42L,
        title = "Sonata de Cobre",
        artist = "Orquesta TicTune",
        artistId = 7L,
        album = "Horas Locales",
        albumId = 99L,
        durationMs = 215_000L,
        uri = "content://media/external/audio/media/42",
        artworkUri = "content://media/external/audio/albumart/99",
        trackNumber = 3,
        dateAddedEpochSec = 1_700_000_000L,
        folder = "Music/Instrumental/",
    )

    @Test
    fun `round trip Song to MediaItem and back preserves all fields`() {
        val mediaItem = MediaItemMapper.toMediaItem(sampleSong, entryId = "entry-1")

        assertEquals("42", mediaItem.mediaId)
        assertEquals(sampleSong.uri, mediaItem.localConfiguration?.uri.toString())
        assertEquals(sampleSong.uri, mediaItem.requestMetadata.mediaUri.toString())
        assertEquals(sampleSong.title, mediaItem.mediaMetadata.title.toString())
        assertEquals(sampleSong.artist, mediaItem.mediaMetadata.artist.toString())
        assertEquals(sampleSong.album, mediaItem.mediaMetadata.albumTitle.toString())
        assertEquals(sampleSong.artworkUri, mediaItem.mediaMetadata.artworkUri.toString())
        assertEquals(3, mediaItem.mediaMetadata.trackNumber)
        assertEquals(215_000L, mediaItem.mediaMetadata.durationMs)

        val restored = MediaItemMapper.toSong(mediaItem)
        assertEquals(sampleSong, restored)

        val queueEntry = MediaItemMapper.toQueueEntry(mediaItem)
        assertNotNull(queueEntry)
        assertEquals("entry-1", queueEntry?.entryId)
        assertEquals(sampleSong, queueEntry?.song)
    }

    @Test
    fun `round trip preserves nullable artworkUri and trackNumber`() {
        val songWithNulls = sampleSong.copy(
            artworkUri = null,
            trackNumber = null,
        )

        val mediaItem = MediaItemMapper.toMediaItem(songWithNulls, entryId = "entry-nulls")
        val restored = MediaItemMapper.toSong(mediaItem)

        assertEquals(songWithNulls, restored)
        assertNull(mediaItem.mediaMetadata.artworkUri)
        assertNull(mediaItem.mediaMetadata.trackNumber)
    }

    @Test
    fun `same song mapped twice without explicit entryId gets distinct entryIds`() {
        val first = MediaItemMapper.toQueueEntry(MediaItemMapper.toMediaItem(sampleSong))
        val second = MediaItemMapper.toQueueEntry(MediaItemMapper.toMediaItem(sampleSong))

        assertNotNull(first)
        assertNotNull(second)
        assertNotEquals(first?.entryId, second?.entryId)
        assertEquals(first?.song, second?.song)
    }

    @Test
    fun `toSong returns null when extras are missing`() {
        val bareItem = androidx.media3.common.MediaItem.Builder()
            .setMediaId("123")
            .build()

        assertNull(MediaItemMapper.toSong(bareItem))
        assertNull(MediaItemMapper.toQueueEntry(bareItem))
    }
}
