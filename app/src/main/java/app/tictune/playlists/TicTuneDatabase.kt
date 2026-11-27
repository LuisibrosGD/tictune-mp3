package app.tictune.playlists

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [PlaylistEntity::class, PlaylistEntryEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class TicTuneDatabase : RoomDatabase() {

    abstract fun playlistDao(): PlaylistDao

    companion object {
        private const val DATABASE_NAME = "tictune.db"

        fun build(context: Context): TicTuneDatabase =
            Room.databaseBuilder(context, TicTuneDatabase::class.java, DATABASE_NAME).build()
    }
}
