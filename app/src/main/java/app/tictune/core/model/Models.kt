package app.tictune.core.model

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val artistId: Long,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val uri: String,
    val artworkUri: String?,
    val trackNumber: Int?,
    val dateAddedEpochSec: Long,
    val folder: String,
)

data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val artworkUri: String?,
    val songCount: Int,
    val year: Int?,
)

data class Artist(val id: Long, val name: String, val albumCount: Int, val songCount: Int)

data class Playlist(
    val id: Long,
    val name: String,
    val songCount: Int,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

data class SearchResults(val songs: List<Song>, val albums: List<Album>, val artists: List<Artist>) {
    val isEmpty: Boolean get() = songs.isEmpty() && albums.isEmpty() && artists.isEmpty()
}

enum class SongSort { TITLE, ARTIST, DATE_ADDED }
enum class ScanState { IDLE, SCANNING }
enum class RepeatMode { OFF, ALL, ONE }
enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class AppPalette { COBRE, MENTA, INDIGO }

data class QueueEntry(
    val entryId: String,
    val song: Song,
)

data class PlaybackState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val currentIndex: Int = -1,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
)

data class AnnouncerSettings(
    val enabled: Boolean = false,
    val intervalMinutes: Int = 30,
    val alignToClock: Boolean = true,
    val voiceVolume: Float = 1.0f,
    val musicDuckLevel: Float = 0.3f,
    val voiceName: String? = null,
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val palette: AppPalette = AppPalette.COBRE,
    val excludedFolders: Set<String> = emptySet(),
    val songSort: SongSort = SongSort.TITLE,
    val announcer: AnnouncerSettings = AnnouncerSettings(),
)

enum class TtsState { INITIALIZING, READY, NO_SPANISH_VOICE, ERROR }

data class TtsVoice(val name: String, val label: String, val requiresNetwork: Boolean)

data class AnnouncerStatus(
    val enabled: Boolean = false,
    val isPlaying: Boolean = false,
    val nextAnnouncementAt: java.time.LocalDateTime? = null,
    val ttsState: TtsState = TtsState.INITIALIZING,
)