package app.tictune.playlists

import app.tictune.core.contract.LibraryRepository
import app.tictune.core.contract.PlaylistRepository
import app.tictune.core.model.Playlist
import app.tictune.core.model.Song
import app.tictune.core.model.SongSort
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class RoomPlaylistRepository @Inject constructor(
    private val dao: PlaylistDao,
    private val libraryRepository: LibraryRepository,
    private val clock: Clock,
) : PlaylistRepository {

    override fun observePlaylists(): Flow<List<Playlist>> =
        dao.observePlaylists().map { playlists -> playlists.map { it.toPlaylist() } }

    override fun observePlaylist(playlistId: Long): Flow<Playlist?> =
        dao.observePlaylist(playlistId).map { playlists -> playlists.firstOrNull()?.toPlaylist() }

    override fun observePlaylistSongs(playlistId: Long): Flow<List<Song>> =
        combine(
            dao.observeEntries(playlistId),
            libraryRepository.observeSongs(SongSort.TITLE),
        ) { entries, songs ->
            val songsById = songs.associateBy { it.id }
            entries.mapNotNull { songsById[it.songId] }
        }.distinctUntilChanged()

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
        val visible = visibleEntries(playlistId)
        val targetIndex = index.coerceAtLeast(0)
        val beforeSongId = visible.getOrNull(targetIndex)?.songId
        val afterSongId = if (beforeSongId == null) visible.lastOrNull()?.songId else null
        dao.insertSong(
            playlistId = playlistId,
            songId = songId,
            beforeSongId = beforeSongId,
            afterSongId = afterSongId,
            updatedAt = clock.millis(),
        )
    }

    override suspend fun removeSong(playlistId: Long, songId: Long) {
        dao.removeSong(playlistId, songId, clock.millis())
    }

    override suspend fun moveSong(playlistId: Long, fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return
        val visible = visibleEntries(playlistId)
        if (fromIndex !in visible.indices || toIndex !in visible.indices) return
        dao.moveSong(
            playlistId = playlistId,
            movedSongId = visible[fromIndex].songId,
            destinationSongId = visible[toIndex].songId,
            updatedAt = clock.millis(),
        )
    }

    private suspend fun visibleEntries(playlistId: Long): List<PlaylistEntryEntity> {
        val entries = dao.entries(playlistId)
        if (entries.isEmpty()) return emptyList()
        val visibleIds = libraryRepository.getSongsByIds(entries.map { it.songId })
            .map { it.id }
            .toSet()
        return entries.filter { it.songId in visibleIds }
    }

    private fun PlaylistWithCount.toPlaylist(): Playlist = Playlist(
        id = id,
        name = name,
        songCount = songCount,
        createdAtEpochMs = createdAt,
        updatedAtEpochMs = updatedAt,
    )
}
