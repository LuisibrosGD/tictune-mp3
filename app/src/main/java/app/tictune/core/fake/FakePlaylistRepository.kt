package app.tictune.core.fake

import app.tictune.core.contract.LibraryRepository
import app.tictune.core.contract.PlaylistRepository
import app.tictune.core.model.Playlist
import app.tictune.core.model.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakePlaylistRepository(
    private val libraryRepository: LibraryRepository,
) : PlaylistRepository {

    private val playlists = MutableStateFlow(
        listOf(
            Playlist(1, "Favoritas", 3, 1_700_000_000_000, 1_700_100_000_000),
            Playlist(2, "Para el coche", 4, 1_700_000_100_000, 1_700_200_000_000),
            Playlist(3, "Nuevas", 2, 1_700_000_200_000, 1_700_050_000_000),
        ),
    )
    private val entries = MutableStateFlow(
        mapOf(
            1L to listOf(1001L, 1003L, 1005L),
            2L to listOf(1002L, 1004L, 1006L, 1007L),
            3L to listOf(1008L, 1009L),
        ),
    )
    private var nextId = 4L

    override fun observePlaylists(): Flow<List<Playlist>> =
        playlists.map { list -> list.sortedByDescending { it.updatedAtEpochMs } }

    override fun observePlaylist(playlistId: Long): Flow<Playlist?> =
        playlists.map { list -> list.firstOrNull { it.id == playlistId } }

    override fun observePlaylistSongs(playlistId: Long): Flow<List<Song>> =
        entries.map { map -> map[playlistId].orEmpty() }
            .map { ids -> libraryRepository.getSongsByIds(ids) }

    override suspend fun create(name: String): Long {
        val clean = name.trim()
        require(clean.isNotBlank()) { "El nombre de la playlist no puede estar en blanco" }
        val now = System.currentTimeMillis()
        val id = nextId++
        playlists.update { it + Playlist(id, clean, 0, now, now) }
        entries.update { it + (id to emptyList()) }
        return id
    }

    override suspend fun rename(playlistId: Long, name: String) {
        val clean = name.trim()
        require(clean.isNotBlank()) { "El nombre de la playlist no puede estar en blanco" }
        playlists.update { list ->
            list.map { if (it.id == playlistId) it.copy(name = clean, updatedAtEpochMs = System.currentTimeMillis()) else it }
        }
    }

    override suspend fun delete(playlistId: Long) {
        playlists.update { list -> list.filterNot { it.id == playlistId } }
        entries.update { it - playlistId }
    }

    override suspend fun addSongs(playlistId: Long, songIds: List<Long>): Int {
        val current = entries.value[playlistId].orEmpty()
        val added = songIds.distinct().filterNot { it in current }
        if (added.isEmpty()) return 0
        setEntries(playlistId, current + added)
        return added.size
    }

    override suspend fun insertSong(playlistId: Long, songId: Long, index: Int) {
        val current = entries.value[playlistId].orEmpty().toMutableList()
        current.add(index.coerceIn(0, current.size), songId)
        setEntries(playlistId, current)
    }

    override suspend fun removeSong(playlistId: Long, songId: Long) {
        val current = entries.value[playlistId].orEmpty()
        setEntries(playlistId, current - songId)
    }

    override suspend fun moveSong(playlistId: Long, fromIndex: Int, toIndex: Int) {
        val current = entries.value[playlistId].orEmpty().toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices) return
        val song = current.removeAt(fromIndex)
        current.add(toIndex, song)
        setEntries(playlistId, current)
    }

    private fun setEntries(playlistId: Long, songIds: List<Long>) {
        entries.update { it + (playlistId to songIds) }
        playlists.update { list ->
            list.map {
                if (it.id == playlistId) {
                    it.copy(songCount = songIds.size, updatedAtEpochMs = System.currentTimeMillis())
                } else {
                    it
                }
            }
        }
    }
}