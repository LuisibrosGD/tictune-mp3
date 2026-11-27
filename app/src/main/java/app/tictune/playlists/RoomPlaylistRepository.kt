package app.tictune.playlists

import app.tictune.core.contract.LibraryRepository
import app.tictune.core.contract.PlaylistRepository
import app.tictune.core.model.Playlist
import app.tictune.core.model.Song
import app.tictune.core.model.SongSort
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest

class RoomPlaylistRepository @Inject constructor(
    private val dao: PlaylistDao,
    private val libraryRepository: LibraryRepository,
    private val clock: Clock,
) : PlaylistRepository {

    override fun observePlaylists(): Flow<List<Playlist>> =
        dao.observePlaylists().map { playlists -> playlists.map { it.toPlaylist() } }

    override fun observePlaylist(playlistId: Long): Flow<Playlist?> =
        dao.observePlaylist(playlistId).map { playlists -> playlists.firstOrNull()?.toPlaylist() }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observePlaylistSongs(playlistId: Long): Flow<List<Song>> =
        combine(
            dao.observeEntries(playlistId),
            libraryRepository.observeSongs(SongSort.TITLE),
        ) { entries, _ -> entries.map { it.songId } }
            .mapLatest { songIds -> libraryRepository.getSongsByIds(songIds) }
            .distinctUntilChanged()

    override suspend fun create(name: String): Long {
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "El nombre de la playlist no puede estar en blanco" }
        val now = clock.millis()
        return dao.insertPlaylist(
            PlaylistEntity(name = cleanName, createdAt = now, updatedAt = now),
        )
    }

    override suspend fun rename(playlistId: Long, name: String) {
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "El nombre de la playlist no puede estar en blanco" }
        dao.renamePlaylist(playlistId, cleanName, clock.millis())
    }

    override suspend fun delete(playlistId: Long) {
        dao.deletePlaylist(playlistId)
    }

    override suspend fun addSongs(playlistId: Long, songIds: List<Long>): Int =
        dao.addSongs(playlistId, songIds, clock.millis())

    override suspend fun insertSong(playlistId: Long, songId: Long, index: Int) {
        dao.insertSong(playlistId, songId, index, clock.millis())
    }

    override suspend fun removeSong(playlistId: Long, songId: Long) {
        dao.removeSong(playlistId, songId, clock.millis())
    }

    override suspend fun moveSong(playlistId: Long, fromIndex: Int, toIndex: Int) {
        dao.moveSong(playlistId, fromIndex, toIndex, clock.millis())
    }

    private fun PlaylistWithCount.toPlaylist(): Playlist = Playlist(
        id = id,
        name = name,
        songCount = songCount,
        createdAtEpochMs = createdAt,
        updatedAtEpochMs = updatedAt,
    )
}
