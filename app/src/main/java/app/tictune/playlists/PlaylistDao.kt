package app.tictune.playlists

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class PlaylistDao {

    @Query(
        """
        SELECT p.id AS id, p.name AS name, p.createdAt AS createdAt, p.updatedAt AS updatedAt,
               COUNT(e.songId) AS songCount
        FROM playlists p LEFT JOIN playlist_entries e ON e.playlistId = p.id
        GROUP BY p.id
        ORDER BY p.updatedAt DESC, p.id DESC
        """,
    )
    abstract fun observePlaylists(): Flow<List<PlaylistWithCount>>

    @Query(
        """
        SELECT p.id AS id, p.name AS name, p.createdAt AS createdAt, p.updatedAt AS updatedAt,
               COUNT(e.songId) AS songCount
        FROM playlists p LEFT JOIN playlist_entries e ON e.playlistId = p.id
        WHERE p.id = :playlistId
        GROUP BY p.id
        """,
    )
    abstract fun observePlaylist(playlistId: Long): Flow<List<PlaylistWithCount>>

    @Query("SELECT * FROM playlist_entries WHERE playlistId = :playlistId ORDER BY position ASC")
    abstract fun observeEntries(playlistId: Long): Flow<List<PlaylistEntryEntity>>

    @Query("SELECT * FROM playlist_entries WHERE playlistId = :playlistId ORDER BY position ASC")
    abstract suspend fun entries(playlistId: Long): List<PlaylistEntryEntity>

    @Query("SELECT songId FROM playlist_entries WHERE playlistId = :playlistId")
    abstract suspend fun songIds(playlistId: Long): List<Long>

    @Query("SELECT * FROM playlist_entries WHERE playlistId = :playlistId AND songId = :songId LIMIT 1")
    abstract suspend fun entry(playlistId: Long, songId: Long): PlaylistEntryEntity?

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_entries WHERE playlistId = :playlistId")
    abstract suspend fun maxPosition(playlistId: Long): Int

    @Query("SELECT EXISTS(SELECT 1 FROM playlists WHERE id = :playlistId)")
    abstract suspend fun playlistExists(playlistId: Long): Boolean

    @Insert
    abstract suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Insert
    abstract suspend fun insertEntry(entry: PlaylistEntryEntity)

    @Update
    abstract suspend fun updateEntries(entries: List<PlaylistEntryEntity>)

    @Query("UPDATE playlists SET name = :name, updatedAt = :updatedAt WHERE id = :playlistId")
    abstract suspend fun renamePlaylist(playlistId: Long, name: String, updatedAt: Long)

    @Query("UPDATE playlists SET updatedAt = :updatedAt WHERE id = :playlistId")
    abstract suspend fun touchPlaylist(playlistId: Long, updatedAt: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    abstract suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_entries WHERE playlistId = :playlistId AND songId = :songId")
    abstract suspend fun deleteEntry(playlistId: Long, songId: Long)

    @Query("UPDATE playlist_entries SET position = position + 1 WHERE playlistId = :playlistId AND position >= :position")
    abstract suspend fun shiftPositionsUp(playlistId: Long, position: Int)

    @Query("UPDATE playlist_entries SET position = position - 1 WHERE playlistId = :playlistId AND position > :position")
    abstract suspend fun shiftPositionsDown(playlistId: Long, position: Int)

    @Transaction
    open suspend fun addSongs(playlistId: Long, songIds: List<Long>, updatedAt: Long): Int {
        if (!playlistExists(playlistId)) return 0
        val existing = songIds(playlistId).toSet()
        var position = maxPosition(playlistId)
        var added = 0
        for (songId in songIds.distinct()) {
            if (songId in existing) continue
            insertEntry(PlaylistEntryEntity(playlistId = playlistId, songId = songId, position = ++position))
            added++
        }
        if (added > 0) touchPlaylist(playlistId, updatedAt)
        return added
    }

    @Transaction
    open suspend fun insertSong(
        playlistId: Long,
        songId: Long,
        beforeSongId: Long?,
        afterSongId: Long?,
        updatedAt: Long,
    ) {
        if (!playlistExists(playlistId)) return
        if (entry(playlistId, songId) != null) return
        val current = entries(playlistId)
        val target = when {
            beforeSongId != null ->
                current.indexOfFirst { it.songId == beforeSongId }.takeIf { it >= 0 } ?: current.size
            afterSongId != null ->
                current.indexOfFirst { it.songId == afterSongId }
                    .takeIf { it >= 0 }
                    ?.plus(1)
                    ?: current.size
            else -> current.size
        }
        shiftPositionsUp(playlistId, target)
        insertEntry(PlaylistEntryEntity(playlistId = playlistId, songId = songId, position = target))
        touchPlaylist(playlistId, updatedAt)
    }

    @Transaction
    open suspend fun removeSong(playlistId: Long, songId: Long, updatedAt: Long) {
        val current = entry(playlistId, songId) ?: return
        deleteEntry(playlistId, songId)
        shiftPositionsDown(playlistId, current.position)
        touchPlaylist(playlistId, updatedAt)
    }

    @Transaction
    open suspend fun moveSong(
        playlistId: Long,
        movedSongId: Long,
        destinationSongId: Long,
        updatedAt: Long,
    ) {
        if (movedSongId == destinationSongId) return
        val current = entries(playlistId).toMutableList()
        val fromIndex = current.indexOfFirst { it.songId == movedSongId }
        val destinationIndex = current.indexOfFirst { it.songId == destinationSongId }
        if (fromIndex < 0 || destinationIndex < 0) return
        val moved = current.removeAt(fromIndex)
        current.add(destinationIndex, moved)
        updateEntries(current.mapIndexed { index, item -> item.copy(position = index) })
        touchPlaylist(playlistId, updatedAt)
    }
}
