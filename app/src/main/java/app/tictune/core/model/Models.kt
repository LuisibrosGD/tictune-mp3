package app.tictune.core.model

data class Song(
    val id: Long,              // MediaStore.Audio.Media._ID
    val title: String,
    val artist: String,        // "Artista desconocido" si MediaStore trae <unknown>
    val artistId: Long,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val uri: String,           // content://media/external/audio/media/{id}
    val artworkUri: String?,   // carátula de esta canción (…/audio/media/{id}/albumart) o null
    val trackNumber: Int?,
    val dateAddedEpochSec: Long,
    val folder: String,        // ruta relativa, p. ej. "Music/Rock/"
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
enum class AppPalette { COBRE, MENTA, INDIGO }   // las 3 paletas del Figma (página Paletas)

data class QueueEntry(
    val entryId: String,       // único por entrada de la cola (la misma canción puede repetirse)
    val song: Song,
)

enum class SourceKind { PLAYLIST, ALBUM, ARTIST, ALL_SONGS, SEARCH, MOST_PLAYED, RECENT }

/** De dónde salió la cola. [name] es el de la playlist, álbum o artista; vacío en los demás. */
data class QueueSource(val kind: SourceKind, val name: String = "")

data class PlaybackState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val currentIndex: Int = -1,          // índice en `queue` (orden de reproducción)
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val source: QueueSource? = null,
)

data class AnnouncerSettings(
    val enabled: Boolean = false,
    val intervalMinutes: Int = 30,       // 1..180
    val alignToClock: Boolean = true,
    val voiceVolume: Float = 1.0f,       // 0.1..1.0
    val musicDuckLevel: Float = 0.3f,    // 0.1..0.8 · volumen relativo de la música mientras habla
    val voiceName: String? = null,       // null = voz por defecto del motor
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
    val nextAnnouncementAt: java.time.LocalDateTime? = null,  // null si está apagado o en pausa
    val ttsState: TtsState = TtsState.INITIALIZING,
)