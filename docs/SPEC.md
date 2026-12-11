# TicTune · Especificación v1.1.1

Fuente: plan aprobado por el dueño (Fase 0). Lo que el plan ya decidió no se reabre aquí. Este documento lo mantiene el Auditor (Claude). Si una tarea necesita cambiar un contrato o un criterio, lo propone en su PR y el Auditor actualiza este archivo; ningún ejecutor lo edita.

**v1.1 (2026-11-27).** El dueño probó la 1.0.0 y pidió cuatro cambios, más la versión nueva. Lo nuevo o cambiado lleva la marca *(v1.1)*:
1. Intervalo de Decir la hora desde **1 minuto** en todos los builds (P11, §5.4, CA-11.5, CA-11.6).
2. **Círculo arrastrable** en la barra de progreso del Reproductor completo (P9, CA-9.1, CA-9.7).
3. **Sin botón Cola**: se quita el botón de P9 y la pantalla P10, que queda inalcanzable (CA-9.8).
4. **Selección múltiple de canciones** (mantener pulsado) para agregarlas de una vez a una playlist nueva o existente (P6, §4.2 «Selección múltiple», CA-S.1 a CA-S.7).
5. Versión **1.1.0** (`versionCode 2`) y APK release nuevo (CA-Q.5).

**v1.1.1 (2026-11-28).** Arreglo: varias canciones mostraban la misma carátula. La carátula de cada canción se pide **por archivo** y no por álbum (§3.3, §3.5). Versión **1.1.1** (`versionCode 3`, CA-Q.5). Lo cambiado lleva la marca *(v1.1.1)*.

Convenciones: **DEBE** = obligatorio y se audita. **CA-x.y** = criterio de aceptación verificable. Todo el texto visible de la app está en español (sin otros idiomas en la v1).

---

## 1. Visión y alcance

**Visión.** TicTune es un reproductor de música local para Android con una función propia: mientras suena la música, una voz dice la hora cada cierto intervalo ("Son las tres y media de la tarde"), bajando la música mientras habla.

**Alcance v1**
- Biblioteca de archivos de audio locales (MediaStore): canciones, álbumes y artistas, con búsqueda.
- Reproductor con cola (interna; desde la v1.1 no hay pantalla para verla ni editarla), aleatorio y repetir (apagado / todo / una), mini‑player, notificación y controles en pantalla de bloqueo (Media3).
- Playlists propias (Room): crear, renombrar, eliminar, agregar (una canción o varias a la vez, v1.1), quitar y reordenar.
- **Decir la hora**: intervalo configurable (1 a 180 min), alineado o no al reloj, solo mientras suena música, con ducking.
- Ajustes: tema (claro / oscuro / sistema), carpetas excluidas, reescanear y acerca de.
- Entrega: **un APK** firmado localmente para el teléfono del dueño.

**Fuera de alcance v1**
- Streaming, radios, podcasts o cualquier fuente de red. La app **no** pide el permiso `INTERNET`.
- Publicación en Play Store, cuentas, sincronización en la nube, analítica.
- Edición de etiquetas (ID3), letras, ecualizador, crossfade.
- Widgets, Android Auto, Wear OS, Chromecast.
- Recordar la cola y la posición entre reinicios de la app (la cola vive mientras vive el servicio).
- Diseños específicos para tableta u horizontal. La app está pensada para teléfono en vertical; al rotar no debe cerrarse ni perder estado.
- Color dinámico (Material You). La app trae sus 3 paletas propias (Cobre, Menta, Índigo, cada una en claro y oscuro) y el usuario elige una en Ajustes (P12). Los colores de las 3 están en la página Paletas del Figma; las pantallas del Figma se dibujan solo con Cobre.

---

## 2. Stack y versiones

Un solo módulo Gradle `:app`. Los límites entre tareas se marcan por **paquetes** (sección 3), no por módulos: con cuatro agentes en paralelo, un único `build.gradle.kts` controlado por T1 evita conflictos de Gradle.

| Pieza | Decisión |
|---|---|
| Lenguaje | Kotlin 2.x (plugin `org.jetbrains.kotlin.plugin.compose`), JVM toolchain 17 (JDK 17 instalado) |
| Build | Gradle Kotlin DSL + catálogo `gradle/libs.versions.toml`. Solo versiones **estables** (sin alpha/beta/rc) |
| SDK | `minSdk 26`. `compileSdk 37` y `targetSdk 37` (plataforma `android-37.0` instalada). Si ningún AGP estable soporta 37, se usa 36 en ambos y T1 lo anota en su PR |
| UI | Jetpack Compose con BOM, Material 3, `material-icons-extended`, Navigation Compose con rutas tipadas (`@Serializable`), `lifecycle-runtime-compose` |
| DI | Hilt (+ KSP), `hilt-navigation-compose` |
| Reproducción | Media3: `media3-exoplayer`, `media3-session` (MediaSessionService + MediaController) |
| Voz | `android.speech.tts.TextToSpeech` del sistema |
| Persistencia | Room (+ KSP) para playlists. Preferences DataStore para ajustes |
| Imágenes | Coil 3 (`coil-compose`) para carátulas desde `content://` |
| Asíncrono | Kotlin Coroutines + Flow. `java.time` (disponible desde API 26) |
| Tests | JUnit 4, `kotlinx-coroutines-test`, Turbine, Robolectric (Room y Compose en JVM), `androidx.compose.ui:ui-test-junit4`. **Sin librerías de mocks**: se usan fakes |

Versiones mínimas (T1 fija en el catálogo la última estable que sea ≥ a estas y compatible con JDK 17 y el `compileSdk`): AGP 8.7, Kotlin 2.0.21, Compose BOM 2024.12.01, Media3 1.5.0, Room 2.6.1, DataStore 1.1.1, Hilt 2.52, Navigation 2.8.5, Coil 3.0.4, Robolectric 4.14.

`namespace` y `applicationId`: **`app.tictune`**. Nombre visible: **TicTune**.

### 2.1 Permisos por versión de Android

| Permiso | API | Tipo | Uso |
|---|---|---|---|
| `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`) | 26–32 | runtime | leer la música |
| `READ_MEDIA_AUDIO` | 33+ | runtime | leer la música |
| `POST_NOTIFICATIONS` | 33+ | runtime, **opcional** | se pide en el primer arranque; si se niega, la app funciona igual |
| `FOREGROUND_SERVICE` | 28+ | normal | servicio de reproducción |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | 34+ | normal | tipo `mediaPlayback` del servicio |
| `WAKE_LOCK` | todas | normal | `WAKE_MODE_LOCAL` de ExoPlayer: el temporizador y la música siguen con la pantalla apagada |

No se declaran `INTERNET`, `MANAGE_EXTERNAL_STORAGE` ni `READ_MEDIA_VISUAL_USER_SELECTED`.

Servicio en el manifiesto (lo escribe T1):
```xml
<service
    android:name=".player.PlaybackService"
    android:exported="true"
    android:foregroundServiceType="mediaPlayback">
    <intent-filter>
        <action android:name="androidx.media3.session.MediaSessionService" />
    </intent-filter>
</service>
```

---

## 3. Arquitectura

### 3.1 Capas

```
ui (Compose + ViewModel + UiState)          ← T5
        │ usa solo interfaces de core.contract
core.contract (interfaces) + core.model     ← T1, congelado
        ▲ implementan
player (T2) · timeannouncer (T3) · library, playlists (T4) · core.settings (T1)
```

- Flujo unidireccional: la UI envía acciones al ViewModel; el ViewModel expone un único `StateFlow<XUiState>` (`stateIn(WhileSubscribed(5_000))`).
- La UI **nunca** usa `MediaController`, `ContentResolver`, Room, DataStore ni `TextToSpeech` directamente: solo las interfaces de `core.contract`.
- No hay capa de casos de uso separada en la v1: los ViewModels llaman a los repositorios. Si una lógica se repite en 3+ ViewModels, se extrae a `ui/common`.
- Inyección con Hilt. Cada implementación se enlaza en el módulo Hilt **de su propio paquete**.

### 3.2 Paquetes y dueños

Raíz de código: `app/src/main/java/app/tictune/`. Los tests van en `app/src/test/java/app/tictune/<mismo paquete>`.

| Paquete / archivo | Dueño | Contenido |
|---|---|---|
| `TicTuneApplication.kt`, `MainActivity.kt` | T1 | `@HiltAndroidApp`, `enableEdgeToEdge()`, `setContent { TicTuneApp() }` |
| `core/model/` | T1, **congelado** | modelos de dominio en Kotlin puro (sección 3.3) |
| `core/contract/` | T1, **congelado** | interfaces entre tareas (sección 3.4) |
| `core/fake/` | T1, **congelado** | fakes en memoria de cada interfaz, con datos de ejemplo, para previews, tests y andamiaje |
| `core/settings/` | T1 | `DataStoreSettingsRepository` |
| `core/permissions/` | T1 | qué permiso pedir según la API (`AudioPermission`) |
| `core/di/` | T1 | DataStore, `Clock`, dispatchers |
| `player/` | T2 (Antigravity) | `PlaybackService`, ExoPlayer, `PlayerController`, foco de audio, notificación |
| `timeannouncer/` | T3 (Command Code) | temporizador, frases, TTS |
| `library/` | T4 (Command Code) | MediaStore |
| `playlists/` | T4 (Command Code) | Room: base de datos, DAO, entidades |
| `ui/` | T1 crea el esqueleto; **desde que T1 se mergea, el dueño es T5 (Antigravity)** | tema, navegación, pantallas, ViewModels, componentes |
| `app/src/main/AndroidManifest.xml`, `build.gradle.kts`, `settings.gradle.kts`, `gradle/libs.versions.toml`, `.github/` | T1, **congelado** después de T1 | |
| `res/values/strings.xml`, `res/values/themes.xml`, `res/drawable*/ic_*` de UI | T5 (T1 los crea) | |
| `res/values/strings_player.xml`, `strings_timeannouncer.xml`, `strings_library.xml` | T2, T3, T4 respectivamente | textos propios de cada tarea |

Reglas:
1. Nadie edita archivos de otro dueño. Si hace falta, se pide en el PR y lo decide el Auditor.
2. **Andamiaje de T1:** para que la app compile y arranque en cada etapa, T1 crea en cada paquete ajeno un módulo Hilt que enlaza la interfaz con su fake (`player/di/PlayerModule.kt`, `timeannouncer/di/TimeAnnouncerModule.kt`, `library/di/LibraryModule.kt`, `playlists/di/PlaylistsModule.kt`) y un `PlaybackService` mínimo. Esos archivos **pasan a ser del dueño del paquete**, que cambia el enlace a su implementación real.
3. Dependencias nuevas: T1 declara de entrada todas las de la sección 2. Si otra tarea necesita una más, la pide en su PR; no la añade por su cuenta.
4. Los contratos (`core/model`, `core/contract`) solo cambian con aprobación del Auditor y un PR propio, nunca dentro de un PR de feature.

### 3.3 Modelos (`core/model`)

```kotlin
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
```

*(v1.1)* El comentario de `intervalMinutes` pasa de `5..180 (1 permitido solo en builds debug)` a `1..180`. Es el único cambio en `core/model` y lo hace la tarea A de la v1.1 (PLAN §5); no cambia ninguna firma. `core/contract` no cambia: `moveQueueItem` y `removeQueueItem` siguen en `PlayerController` aunque la UI ya no los use.

### 3.4 Contratos (`core/contract`)

Estas firmas son la frontera entre T2, T3, T4 y T5. T1 las copia **tal cual**, con su KDoc.

```kotlin
package app.tictune.core.contract

/** T1. Ajustes persistidos en DataStore. Valores fuera de rango se recortan (coerceIn) al guardar. */
interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setPalette(palette: AppPalette)
    suspend fun setSongSort(sort: SongSort)
    suspend fun setExcludedFolders(folders: Set<String>)
    suspend fun updateAnnouncer(transform: (AnnouncerSettings) -> AnnouncerSettings)
}

/** T4. Fuente: MediaStore. Todos los Flow se reemiten cuando MediaStore cambia (ContentObserver)
 *  o cambian las carpetas excluidas. Sin permiso de lectura, emiten listas vacías. */
interface LibraryRepository {
    val scanState: StateFlow<ScanState>
    fun observeSongs(sort: SongSort): Flow<List<Song>>
    fun observeAlbums(): Flow<List<Album>>                 // orden alfabético
    fun observeAlbum(albumId: Long): Flow<Album?>
    fun observeAlbumSongs(albumId: Long): Flow<List<Song>> // por número de pista, luego título
    fun observeArtists(): Flow<List<Artist>>               // orden alfabético
    fun observeArtist(artistId: Long): Flow<Artist?>
    fun observeArtistAlbums(artistId: Long): Flow<List<Album>>
    fun observeArtistSongs(artistId: Long): Flow<List<Song>>
    /** Todas las carpetas que contienen audio, incluidas las excluidas. */
    fun observeFolders(): Flow<List<String>>
    /** Mantiene el orden de `ids` y omite los que ya no existen. */
    suspend fun getSongsByIds(ids: List<Long>): List<Song>
    /** Sin distinguir mayúsculas ni tildes. Consulta vacía o en blanco → resultados vacíos. */
    suspend fun search(query: String): SearchResults
    /** Vuelve a consultar MediaStore y pide un escaneo de la carpeta Music. Se llama al conceder el permiso. */
    suspend fun rescan()
}

/** T4. Room. Una canción aparece como máximo una vez por playlist. */
interface PlaylistRepository {
    fun observePlaylists(): Flow<List<Playlist>>           // más reciente actualizada primero
    fun observePlaylist(playlistId: Long): Flow<Playlist?>
    /** En el orden guardado; omite canciones que ya no están en MediaStore. */
    fun observePlaylistSongs(playlistId: Long): Flow<List<Song>>
    /** Nombre recortado; en blanco → IllegalArgumentException. Devuelve el id. */
    suspend fun create(name: String): Long
    suspend fun rename(playlistId: Long, name: String)
    suspend fun delete(playlistId: Long)
    /** Agrega al final las que no estén ya. Devuelve cuántas agregó. */
    suspend fun addSongs(playlistId: Long, songIds: List<Long>): Int
    suspend fun insertSong(playlistId: Long, songId: Long, index: Int)  // para "Deshacer"
    suspend fun removeSong(playlistId: Long, songId: Long)
    suspend fun moveSong(playlistId: Long, fromIndex: Int, toIndex: Int)
}

/** T2. Lo usa la UI. Implementado con MediaController conectado a PlaybackService.
 *  Los métodos no bloquean: si aún no hay conexión, la orden se ejecuta al conectar.
 *  Índices = posiciones en `queue`, que siempre está en ORDEN DE REPRODUCCIÓN (también con aleatorio). */
interface PlayerController {
    val playbackState: StateFlow<PlaybackState>   // positionMs se actualiza al menos cada 500 ms mientras suena
    val queue: StateFlow<List<QueueEntry>>
    /** Reemplaza la cola. Con shuffle = true activa aleatorio y empieza por una canción al azar. */
    fun playSongs(songs: List<Song>, startIndex: Int = 0, shuffle: Boolean = false)
    fun play()
    fun pause()
    fun togglePlayPause()
    fun skipToNext()
    /** Si la posición es > 3 s, vuelve al inicio de la canción; si no, va a la anterior. */
    fun skipToPrevious()
    fun seekTo(positionMs: Long)
    fun skipToQueueIndex(index: Int)
    fun setShuffleEnabled(enabled: Boolean)
    fun setRepeatMode(mode: RepeatMode)
    fun moveQueueItem(fromIndex: Int, toIndex: Int)
    fun removeQueueItem(index: Int)               // quitar la actual pasa a la siguiente
}

/** T2. Lo usa T3 dentro del mismo proceso (sin MediaController). */
interface PlaybackStatusSource {
    /** Igual a Player.isPlaying del ExoPlayer del servicio. false si el servicio no existe. */
    val isPlaying: StateFlow<Boolean>
}

/** T3. Singleton. PlaybackService (T2) llama start() en onCreate y stop() en onDestroy. */
interface TimeAnnouncer {
    val status: StateFlow<AnnouncerStatus>
    val voices: StateFlow<List<TtsVoice>>          // solo voces en español del motor
    fun start()
    fun stop()
    /** Dice la hora actual con los ajustes actuales, aunque no suene música ni esté activado.
     *  Devuelve false si el TTS no está listo. */
    suspend fun speakTest(): Boolean
}
```

### 3.5 Detalles técnicos que se auditan

- **T2, foco de audio:** un único dueño del foco en todo el proceso: `player/AudioFocusController`. ExoPlayer se crea con `setAudioAttributes(USAGE_MEDIA / CONTENT_TYPE_MUSIC, handleAudioFocus = false)`, `setHandleAudioBecomingNoisy(true)` y `setWakeMode(C.WAKE_MODE_LOCAL)`. La petición de foco usa `AUDIOFOCUS_GAIN` y `setWillPauseWhenDucked(true)` (así el sistema no atenúa por su cuenta y nos entrega el aviso). Respuestas (ver skill `media-playback-footguns › audio-focus-multiplayer`):

  | Cambio de foco | Respuesta |
  |---|---|
  | `LOSS` | pausar, sin reanudar después |
  | `LOSS_TRANSIENT` | pausar y recordar si sonaba; al recuperar, reanudar solo si sonaba |
  | `LOSS_TRANSIENT_CAN_DUCK` | **no pausar**: bajar la música a `announcer.musicDuckLevel` en ~200 ms |
  | `GAIN` | volver al nivel normal en ~200 ms; reanudar solo si se pausó por `LOSS_TRANSIENT` |

  La atenuación va en su **propia línea de ganancia** (`player.volume = duckGain`), nunca en el volumen del sistema. Toda orden de reproducir (UI, notificación, auriculares) pide el foco antes; si se niega, no suena.
- **T3, frase sobre la música:** pide `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` con `USAGE_ASSISTANCE_NAVIGATION_GUIDANCE / CONTENT_TYPE_SPEECH`, habla y lo abandona en `onDone`, `onError` o `onStop` (y como seguridad a los 15 s). Esa petición hace que el `AudioFocusController` de T2 reciba `LOSS_TRANSIENT_CAN_DUCK` y baje la música; al abandonarla recibe `GAIN` y la sube. Así el mismo ajuste "cuánto baja la música" vale para TicTune y para avisos de otras apps (GPS).
- **Carátulas** *(v1.1.1)*:
  - `Song.artworkUri` = `content://media/external/audio/media/{id}/albumart`: la miniatura que MediaStore saca **de ese archivo**. Nunca es `null` en la biblioteca real. La usan las filas de canciones, el mini‑player, el reproductor, el menú por canción y la notificación (`MediaItem.setArtworkUri`).
  - `Album.artworkUri` = `content://media/external/audio/albumart/{albumId}`, o `null` si no hay `albumId`. La usan la tarjeta y la cabecera del detalle de álbum.
  - No se usa la URI del álbum para las canciones: MediaStore genera una sola imagen por `albumId`, sacada de un solo archivo, y junta en un `albumId` canciones de discos distintos (sin etiqueta de álbum, el álbum es el nombre de la carpeta). Por eso varias canciones mostraban la misma carátula.
  - Coil muestra un marcador (icono de nota sobre `surfaceVariant`) si no carga.
  - **Límites:**
    - **Android 9 o anterior:** MediaStore prueba primero la carátula del álbum también en la ruta por canción, así que allí canciones de un mismo `albumId` pueden seguir compartiendo carátula. Arreglarlo pediría leer la imagen embebida (`MediaMetadataRetriever.embeddedPicture`) con un `Fetcher` de Coil y un `BitmapLoader` de Media3; queda fuera de la v1.1.1.
    - **Canción sin imagen embebida:** muestra el jpg/png de su carpeta, si lo hay (el mismo para todas las canciones de esa carpeta; Android no lo busca en `Download`), o el marcador. No hereda la imagen de otra pista de su álbum.
    - La tarjeta de un álbum que junta canciones distintas (p. ej. «Download») muestra una sola imagen.
- **Notificación (T2):** `DefaultMediaNotificationProvider` de Media3, icono pequeño `R.drawable.ic_notification` (lo crea T1), `setSessionActivity` abre `MainActivity` con el extra `open_player = true`.
- **Edge‑to‑edge:** obligatorio (targetSdk ≥ 35). Las pantallas respetan `WindowInsets`.

---

## 4. Navegación y pantallas

### 4.1 Mapa

```
Permisos ──(concedido)──► Shell
Shell = TopAppBar [Buscar] [Ajustes] + contenido de la pestaña + Mini‑player + NavigationBar
  Pestañas: Canciones · Álbumes · Artistas · Playlists
  Álbumes ► Detalle de álbum        Artistas ► Detalle de artista ► Detalle de álbum
  Playlists ► Detalle de playlist (modo edición)
  Buscar ► Detalle de álbum / artista
  Mini‑player ► Reproductor completo ► Ajustes › Decir la hora (indicador del reloj)
  Ajustes generales ► Ajustes › Decir la hora
Hojas: "Agregar a playlist", "Nueva playlist" (diálogo), menú por canción
Modo selección (v1.1): Canciones, Detalle de álbum, Detalle de artista y Buscar (sección Canciones) ► "Agregar a playlist"
```

Rutas tipadas (`ui/navigation/Routes.kt`): `Permissions`, `Songs`, `Albums`, `AlbumDetail(albumId)`, `Artists`, `ArtistDetail(artistId)`, `Playlists`, `PlaylistDetail(playlistId)`, `Search`, `Player`, `Settings`, `AnnouncerSettings`, `ExcludedFolders`. *(v1.1)* La ruta `Queue` se elimina.

Reglas generales:
- La pestaña seleccionada y su pila se conservan al cambiar de pestaña (`saveState`/`restoreState`).
- "Atrás" en una pestaña raíz distinta de Canciones vuelve a Canciones; en Canciones sale de la app.
- El mini‑player solo aparece si `playbackState.currentSong != null` y nunca en Permisos, Reproductor ni Ajustes.
- `Reproductor` entra deslizando desde abajo y se cierra con atrás o deslizando hacia abajo.
- Tocar una canción en cualquier lista llama a `playSongs(listaVisible, índice)` sin abrir el reproductor.
- **Menú por canción** (⋮ en cada fila): "Agregar a playlist", "Ir al álbum", "Ir al artista" (y "Quitar de la playlist" dentro de una playlist).
- **Mantener pulsada** una fila de canción entra en el modo selección (v1.1, ver «Selección múltiple» en §4.2) en las listas que lo tienen.
- Duraciones como `m:ss` (o `h:mm:ss` si ≥ 1 h). Horas en 12 h: `3:30 p. m.`
- Mensajes breves con `Snackbar`.

### 4.2 Pantallas

Cada pantalla tiene su frame en Figma con el mismo número (`NN Nombre / Estado / Tema`, ver PLAN › Fase 2). Si el Figma y este texto difieren en algo visual, manda el Figma; en comportamiento, manda este documento.

#### P1 · Permisos (primer arranque)
- **Contenido:** ilustración, título "Necesitamos acceso a tu música", texto corto ("TicTune solo lee los archivos de audio de tu teléfono. No sube nada a internet."), botón **Permitir**.
- **Acciones:** Permitir pide el permiso de audio de la API (2.1); en API 33+, al concederse, pide luego `POST_NOTIFICATIONS`.
- **Estado "permiso denegado":** texto "Sin acceso a tu música no podemos mostrar tus canciones", botón **Abrir ajustes** (`Settings.ACTION_APPLICATION_DETAILS_SETTINGS`) y botón **Intentar de nuevo** si el sistema aún permite pedirlo.
- **Navegación:** con permiso de audio → Canciones (se quita Permisos de la pila) y se llama a `libraryRepository.rescan()`.
- **CA-1.1** En un arranque sin permiso se muestra P1, no la biblioteca.
- **CA-1.2** API 26–32 pide `READ_EXTERNAL_STORAGE`; API 33+ pide `READ_MEDIA_AUDIO` y después `POST_NOTIFICATIONS`.
- **CA-1.3** Negar notificaciones no bloquea: se entra igual a Canciones.
- **CA-1.4** Negar el audio muestra el estado denegado; Abrir ajustes abre la ficha de la app en Ajustes del sistema.
- **CA-1.5** Si el permiso se concede desde Ajustes del sistema, al volver a la app (`ON_RESUME`) se entra a Canciones sin reiniciar.
- **CA-1.6** Si el permiso se revoca con la app en segundo plano, al volver se muestra P1.

#### P2 · Canciones
- **Contenido:** lista (`LazyColumn`) con carátula 48 dp, título, artista y duración; botón de orden en la barra (Título · Artista · Recientes); FAB "Aleatorio todo".
- **Acciones:** tocar fila = reproducir desde esa canción; mantener pulsada = modo selección (v1.1); ⋮ = menú por canción; orden se guarda en `SettingsRepository.setSongSort`; FAB = `playSongs(todas, shuffle = true)`.
- **Estados:** cargando (indicador mientras no llega la primera emisión o `scanState == SCANNING` con lista vacía); biblioteca vacía ("No encontramos música en tu teléfono", botón **Reescanear**); normal.
- **CA-2.1** Muestra todas las canciones no excluidas con título, artista, duración y carátula o marcador.
- **CA-2.2** Los tres órdenes funcionan (Título A→Z sin distinguir tildes, Artista A→Z, Recientes por fecha de alta descendente) y el elegido se mantiene tras cerrar la app.
- **CA-2.3** Tocar la canción N reproduce esa canción y la cola queda con la lista en el orden visible.
- **CA-2.4** "Aleatorio todo" activa aleatorio y empieza a sonar; oculto si no hay canciones (como el frame del estado vacío).
- **CA-2.5** Con 0 canciones se ve el estado vacío; Reescanear llama a `rescan()`.
- **CA-2.6** La lista de 2 000 canciones desplaza sin tirones visibles (claves estables `key = song.id`).

#### P3 · Álbumes y detalle de álbum
- **Lista:** cuadrícula adaptable (`GridCells.Adaptive(160.dp)`) con carátula cuadrada, título y artista.
- **Detalle:** cabecera con carátula grande, título, artista, año y número de canciones; botones **Reproducir** y **Aleatorio**; lista de pistas con número.
- **CA-3.1** Tocar un álbum abre su detalle.
- **CA-3.2** Reproducir empieza en la pista 1 con la cola del álbum; Aleatorio la baraja.
- **CA-3.3** Tocar una pista reproduce desde ella con la cola del álbum.
- **CA-3.4** Si el álbum deja de existir (archivos borrados), el detalle vuelve atrás con un Snackbar "El álbum ya no está disponible".

#### P4 · Artistas y detalle de artista
- **Lista:** nombre, "N álbumes · M canciones".
- **Detalle:** nombre, fila horizontal de álbumes (abren su detalle), botón **Aleatorio** y la lista de canciones del artista.
- **CA-4.1** Tocar un artista abre su detalle con sus álbumes y canciones.
- **CA-4.2** Tocar un álbum del artista abre el detalle de álbum.
- **CA-4.3** Tocar una canción reproduce desde ella con la cola de canciones del artista.

#### P5 · Playlists y detalle de playlist
- **Lista:** fila "Nueva playlist" arriba y cada playlist con nombre y "N canciones". Estado vacío: "Aún no tienes playlists" con botón **Crear playlist**.
- **Nueva / Renombrar:** diálogo con campo de texto; Crear deshabilitado si está en blanco.
- **Detalle:** nombre, número de canciones, **Reproducir**, **Aleatorio**, lista. Acción **Editar** en la barra (y menú con Renombrar y Eliminar).
- **Modo edición:** asas para reordenar arrastrando (`moveSong`), deslizar para quitar (`removeSong`) con Snackbar **Deshacer** (`insertSong` en la misma posición), botón Listo.
- **Eliminar:** diálogo de confirmación "¿Eliminar «Nombre»? Las canciones no se borran del teléfono."
- **CA-5.1** Crear una playlist con nombre válido la muestra arriba en la lista y abre su detalle.
- **CA-5.2** No se puede crear con nombre en blanco.
- **CA-5.3** Arrastrar cambia el orden y se mantiene tras cerrar la app.
- **CA-5.4** Deslizar quita la canción; Deshacer la devuelve a su posición.
- **CA-5.5** Renombrar y Eliminar funcionan; Eliminar pide confirmación y vuelve a la lista.
- **CA-5.6** Reproducir y Aleatorio usan el orden de la playlist; una playlist vacía muestra "Esta playlist está vacía" y los botones deshabilitados.
- **CA-5.7** Si un archivo de la playlist se borra del teléfono, desaparece de la lista sin errores.

#### P6 · Agregar a playlist (bottom sheet)
- **Contenido:** título "Agregar a playlist", fila **Nueva playlist** y la lista de playlists.
- **Acciones:** tocar una playlist llama a `addSongs` y cierra con Snackbar "Agregada a «Nombre»" o "Ya estaba en «Nombre»" (si devolvió 0). Nueva playlist abre el diálogo, crea y agrega en un paso.
- *(v1.1)* La hoja recibe **una o varias** canciones: desde el menú por canción, una; desde el modo selección, todas las seleccionadas. Con varias, los textos cambian según CA-S.4.
- **CA-6.1** Se abre desde el menú de cualquier canción (P2, P3, P4, P5, P7 y P9) y desde la barra del modo selección. *(v1.1: P10 ya no existe.)*
- **CA-6.2** Agregar una canción repetida no la duplica y avisa.
- **CA-6.3** "Nueva" crea la playlist con la canción ya dentro.

#### Selección múltiple de canciones *(v1.1)*
Sin frame en el Figma: se dibuja con Material 3 y los componentes y tokens que ya existen (fila de canción, barra superior, bottom sheet P6).
- **Dónde:** P2 Canciones, detalle de álbum (P3), detalle de artista (P4) y la sección Canciones de P7 Buscar. **No** en el detalle de playlist (P5 ya tiene su modo edición) ni en P9.
- **Entrar:** mantener pulsada una fila de canción (respuesta háptica `LongPress`). Esa canción queda marcada.
- **En modo selección:**
  - Tocar una fila la marca o la desmarca; no reproduce.
  - Cada fila marcada muestra una casilla marcada y fondo `secondaryContainer`.
  - Se ocultan el ⋮ de las filas y el FAB "Aleatorio todo". El mini‑player y la NavigationBar se quedan.
  - La barra superior se cambia por una **barra contextual**: ✕ (salir), "N seleccionadas" ("1 seleccionada"), **Seleccionar todo** (marca todas las canciones de esa lista; en P7, todas las de la sección Canciones, también las que oculta "Ver todo") y **Agregar a playlist** (icono `PlaylistAdd`).
- **Salir:** ✕, Atrás (sale del modo sin navegar), desmarcar la última, terminar de agregar, o ir a otra pantalla o pestaña (la selección se descarta).
- **Agregar:** abre P6 con las seleccionadas. Llama **una sola vez** a `addSongs(playlistId, ids)` con los ids **en el orden de la lista visible** (no en el orden en que se tocaron). "Nueva playlist" llama a `create` y luego a `addSongs` con todas.
- **CA-S.1** En P2, detalle de álbum, detalle de artista y la sección Canciones de P7, mantener pulsada una canción entra en el modo selección con esa canción marcada. Fuera del modo, un toque sigue reproduciendo (CA-2.3, CA-3.3, CA-4.3, CA-7.3).
- **CA-S.2** En el modo selección, tocar una fila la marca o la desmarca y no reproduce. Las filas marcadas se distinguen y el contador de la barra contextual cambia al momento. El ⋮ y el FAB no se ven.
- **CA-S.3** La barra contextual tiene ✕, "N seleccionadas", Seleccionar todo y Agregar a playlist, con `contentDescription` en español y áreas táctiles ≥ 48 dp. Las filas en modo selección tienen semántica de casilla (`Role.Checkbox` con su estado). ✕, Atrás y desmarcar la última salen del modo sin navegar.
- **CA-S.4** Agregar a playlist abre P6. Al elegir una playlist se llama **una vez** a `addSongs` con los ids en el orden visible y sale un Snackbar: "Se agregaron N a «Nombre»" si entraron todas; "Se agregaron N a «Nombre» (M ya estaban)" si entraron algunas; "Ya estaban en «Nombre»" si no entró ninguna (con plurales correctos para 1). Después se sale del modo selección.
- **CA-S.5** "Nueva playlist" desde el modo selección crea la playlist con **todas** las seleccionadas, en el orden visible, en un paso; Snackbar "Se agregaron N a «Nombre»" y se sale del modo selección. Cancelar el diálogo o cerrar la hoja vuelve al modo selección con la selección intacta.
- **CA-S.6** La selección se conserva al rotar y al cambiar el tema o la paleta. Si una canción seleccionada desaparece de la lista (archivo borrado, carpeta excluida, otra búsqueda en P7), sale de la selección y el contador se actualiza; si no queda ninguna, se sale del modo.
- **CA-S.7** En el detalle de playlist y en P9, mantener pulsada una fila no hace nada nuevo: el modo edición de P5 sigue igual (CA-5.3, CA-5.4).

#### P7 · Buscar
- **Contenido:** campo de texto con foco automático y teclado abierto, botón borrar; resultados en secciones **Canciones**, **Álbumes**, **Artistas** (cada una con máximo 5 y "Ver todo" si hay más; "Ver todo" despliega la sección en la misma pantalla).
- **Comportamiento:** busca 300 ms después de dejar de escribir.
- **Estados:** inicial (sin texto: "Busca canciones, álbumes o artistas"), sin resultados ("Sin resultados para «texto»"), resultados.
- **CA-7.1** "cancion" encuentra "Canción" (sin tildes) y la búsqueda no distingue mayúsculas.
- **CA-7.2** No se lanza más de una búsqueda por cada pausa de 300 ms al escribir.
- **CA-7.3** Tocar una canción la reproduce con la cola de resultados de canciones; tocar álbum o artista abre su detalle.
- **CA-7.4** El texto se conserva al volver desde un detalle y al rotar.

#### P8 · Mini‑player
- **Contenido:** carátula 40 dp, título y artista en una línea cada uno (con elipsis), play/pausa, siguiente y una barra de progreso fina (2 dp) en el borde.
- **Acciones:** tocar la superficie abre el Reproductor; deslizar hacia arriba también.
- **CA-8.1** Aparece encima de la NavigationBar en cuanto hay canción actual y desaparece si la cola se vacía.
- **CA-8.2** Play/pausa y siguiente responden en < 300 ms y el icono refleja `isPlaying`.
- **CA-8.3** La barra de progreso avanza mientras suena y se detiene en pausa.

#### P9 · Reproductor completo
- **Contenido:** barra con "Bajar" (cerrar) y ⋮ (Agregar a playlist, Ir al álbum, Ir al artista); carátula grande; título y artista; **indicador del reloj**; barra de progreso con tiempo transcurrido y total; fila de controles **aleatorio · anterior · play/pausa · siguiente · repetir**. *(v1.1)* Sin botón **Cola**.
- **Indicador del reloj:** chip con icono de reloj y texto según `TimeAnnouncer.status`:
  - activado y sonando: "Próximo anuncio 3:30 p. m."
  - activado y en pausa: "Decir la hora: en pausa"
  - desactivado: "Decir la hora: apagado" (estilo atenuado)
  - TTS sin voz en español: "Decir la hora: falta la voz" (color de error)
  Un toque abre **Ajustes › Decir la hora**.
- **Repetir:** el botón cicla apagado → todo → una, con icono distinto en cada estado (`Repeat`, `Repeat` resaltado, `RepeatOne`).
- **Barra de progreso** *(v1.1)*: lleva un **círculo** (thumb) siempre visible en la posición actual. Se arrastra el círculo o se toca la pista. Durante el arrastre, el círculo y el tiempo transcurrido muestran la posición elegida y las actualizaciones del player no los mueven. Al soltar se llama a `seekTo`. El mini‑player sigue sin círculo (CA-8.3).
- **CA-9.1** *(cambiado en v1.1)* La barra de progreso muestra un círculo en la posición actual, quieto o sonando. Arrastrarlo, o tocar la pista, lo mueve y el tiempo transcurrido enseña la posición elegida. `seekTo` se llama **una sola vez, al soltar**, nunca durante el arrastre, y la posición que llega del player no hace saltar el círculo mientras se arrastra.
- **CA-9.2** Anterior a > 3 s reinicia la canción; a ≤ 3 s va a la anterior.
- **CA-9.3** Aleatorio y repetir cambian de estado al tocarlos y el icono lo muestra; el estado sigue igual tras cerrar y abrir el reproductor.
- **CA-9.4** Repetir "una" repite la misma canción al terminar; "todo" vuelve a la primera tras la última; "apagado" se detiene tras la última.
- **CA-9.5** El indicador del reloj muestra los cuatro textos de arriba según el estado y abre Decir la hora.
- **CA-9.6** La hora del "Próximo anuncio" coincide con la regla de la sección 5.
- **CA-9.7** *(v1.1)* El círculo tiene un área táctil ≥ 48 dp de alto y la barra tiene `contentDescription` en español ("Posición de la canción") con su semántica de progreso. Con duración 0 o desconocida, la barra está deshabilitada y no llama a `seekTo`.
- **CA-9.8** *(v1.1)* P9 no tiene botón Cola y ningún sitio de la app abre la cola. Ya no existen la ruta `Queue`, `ui/queue/**`, sus tests ni los textos `player_queue` y `queue_*`. El ⋮ de P9 sigue con Agregar a playlist, Ir al álbum e Ir al artista.

#### P10 · Cola *(eliminada en v1.1)*
Se quitó con el botón Cola de P9, porque quedaba inalcanzable. Los CA-10.1 a CA-10.4 se retiran. La cola sigue existiendo dentro del player (T2): `playSongs`, siguiente, anterior, aleatorio y repetir no cambian (CA-R.1 a CA-R.3).

#### P11 · Ajustes › Decir la hora
- **Contenido (en este orden):**
  1. Interruptor **Decir la hora** para encenderlo y apagarlo (apagado por defecto). La fila **Decir la hora** de P12 tiene el mismo interruptor.
  2. **Intervalo:** opciones 15 / 30 / 60 min y **Personalizado**. *(v1.1)* El selector va de **1 a 180** en todos los builds, con − y +: de 1 en 1 hasta 10 y de 5 en 5 desde 10 (1, 2, …, 9, 10, 15, 20, …, 180). Rótulo "Minutos (1–180)". Ya no hay preset extra de 1 min en debug.
  3. Interruptor **Alinear al reloj** con la ayuda "Anuncia en horas exactas: en punto, y quince, y treinta…".
  4. Deslizador **Volumen de la voz** (10–100 %).
  5. Deslizador **Bajar la música** (de "un poco" = 0.8 a "mucho" = 0.1; muestra el % del volumen que queda).
  6. **Voz:** lista de voces en español del motor del sistema y enlace "Ajustes de voz del sistema" (`com.android.settings.TTS_SETTINGS`).
  7. Botón **Probar** (llama a `speakTest()`; dice la hora actual).
  8. Nota fija: "Solo anuncia mientras suena música".
  9. Línea de estado: "Próximo anuncio: 3:30 p. m." / "En pausa" / "Apagado".
- **Sin voz en español** (`NO_SPANISH_VOICE`, o el motor en `ERROR`): tarjeta de aviso con botón **Instalar voz** (`TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA`); Probar deshabilitado.
- Los controles 2–7 se ven atenuados (no ocultos) con el interruptor apagado, salvo Probar, que siempre funciona.
- **CA-11.1** Cada cambio se guarda al momento en DataStore y se mantiene tras cerrar la app.
- **CA-11.2** Probar dice la hora actual con la voz y el volumen elegidos, aunque no suene música.
- **CA-11.3** Cambiar intervalo o alineación actualiza "Próximo anuncio" en ≤ 1 s.
- **CA-11.4** Sin voz en español se ve el aviso e Instalar voz abre el instalador del motor.
- **CA-11.5** *(v1.1)* Los presets son exactamente 15, 30 y 60 en debug y en release. En Personalizado, + y − recorren 1, 2, …, 9, 10, 15, 20, …, 180 (+ en 180 y − en 1 no cambian nada). Un valor guardado fuera de esa serie va al vecino de la serie: con 12, + da 15 y − da 10. Elegir 1 min funciona también en el APK release.
- **CA-11.6** *(v1.1)* `DataStoreSettingsRepository` recorta el intervalo a **1..180 en todos los builds**: 1 se guarda como 1 (antes, en release, 5), 0 da 1 y 999 da 180, tanto al guardar como al leer. Ya no depende de `BuildConfig.DEBUG`. Con 1 min alineado y música sonando, anuncia cada minuto en punto.

#### P12 · Ajustes generales
- **Contenido:** **Tema** (Sistema / Claro / Oscuro, selección única), **Paleta** junto a Tema (Cobre / Menta / Índigo, selección única; cada opción con una muestra de sus colores que no depende de la paleta activa), fila **Decir la hora** con su interruptor de encendido/apagado y una flecha que abre P11, **Carpetas excluidas ›** (pantalla con la lista de `observeFolders()` y una casilla por carpeta), **Reescanear biblioteca** (muestra progreso mientras `scanState == SCANNING` y Snackbar al terminar), **Acerca de** (nombre, versión `versionName` ("1.1.1" desde la v1.1.1), "Hecho con Media3 y Jetpack Compose").
- **CA-12.1** Cambiar el tema se aplica al instante en toda la app y persiste.
- **CA-12.2** Excluir una carpeta quita sus canciones de Canciones, Álbumes, Artistas, Buscar y de los detalles; volver a incluirla las devuelve.
- **CA-12.3** Reescanear muestra el progreso y luego la lista actualizada.
- **CA-12.4** Cambiar la paleta se aplica al instante en toda la app, en tema claro y oscuro, sin reiniciar la app ni detener la música, y persiste tras cerrarla. Por defecto es Cobre.

#### P13 · Notificación y pantalla de bloqueo (sistema)
- La dibuja Media3: carátula, título, artista, anterior / play‑pausa / siguiente y progreso. La UI no la implementa; el Figma la muestra como referencia.
- **CA-13.1** Con música sonando hay notificación de reproducción con los controles y la carátula.
- **CA-13.2** Los controles de la notificación, de la pantalla de bloqueo y de auriculares Bluetooth funcionan.
- **CA-13.3** Tocar la notificación abre la app en el Reproductor completo.
- **CA-13.4** Al pausar, la notificación sigue visible y se puede descartar; el servicio deja de ser foreground.
- **CA-13.5** Desconectar los auriculares pausa la música.

### 4.3 Estados visuales comunes
Biblioteca vacía (P2 y equivalentes en P3/P4), cargando, permiso denegado (P1), búsqueda sin resultados (P7), playlist vacía (P5), sin voz en español (P11). Tema claro y oscuro en todas las pantallas (el Figma dibuja ambos al menos para P2, P8, P9 y P11).

**CA-G.1** Todas las pantallas se ven correctamente en tema claro y oscuro con cualquiera de las 3 paletas.
**CA-G.2** Todos los botones de solo icono tienen `contentDescription` en español y áreas táctiles ≥ 48 dp.
**CA-G.3** Rotar o cambiar el tema o la paleta no cierra la app, no detiene la música ni pierde el texto de búsqueda o la pestaña actual.
**CA-G.4** El contenido no queda debajo de la barra de estado ni de la de navegación (edge‑to‑edge con insets).

---

## 5. Decir la hora

### 5.1 Reglas del temporizador

Definiciones: **sonando** = `PlaybackStatusSource.isPlaying == true`. Todo usa la hora local del teléfono (`java.time.Clock` inyectado, para poder testear).

1. **Solo con música sonando.** El temporizador corre únicamente si `announcer.enabled && sonando`. Si no suena, no habla nunca (salvo Probar).
2. **Alinear al reloj = sí.** Los anuncios caen en los múltiplos del intervalo contados desde las 00:00 del día. Intervalo 15 → :00, :15, :30, :45; 30 → :00, :30; 60 → en punto; 20 → :00, :20, :40; 45 → 00:00, 00:45, 01:30…; al llegar a medianoche la cuenta vuelve a empezar desde 00:00 (con 25 min: …23:20, 23:45, 00:00).
   - Próximo anuncio = el primer múltiplo **estrictamente posterior** al momento actual.
   - Al empezar a sonar o reanudar a las 10:14:50 con intervalo 15 → próximo 10:15 (no se exige un intervalo completo de música).
   - Si al reanudar se cayó justo en un múltiplo (10:15:00.000), ese no cuenta: próximo 10:30.
3. **Alinear al reloj = no.** Cuenta **minutos de música sonando**: el anuncio llega cuando se acumulan `intervalMinutes` de reproducción desde el último anuncio (o desde que empezó a sonar).
   - **Pausar** congela lo que falta; **reanudar** sigue la cuenta donde quedó.
   - **Detener** (cola terminada o servicio destruido) reinicia la cuenta al intervalo completo.
4. **Saltar, buscar (seek) o cambiar de canción** no afecta al temporizador en ningún modo.
5. **Cambiar ajustes** (activar, intervalo, alineación) recalcula al momento; en modo no alineado la cuenta vuelve al intervalo completo.
6. **Puntualidad:** el anuncio se dispara a la hora objetivo con un margen de ±2 s. Para soportar cambios de hora o zona, el temporizador espera como máximo 30 s seguidos y recalcula con el reloj en cada despertar. Si se despierta más de 60 s tarde respecto al objetivo (dispositivo dormido), ese anuncio se salta y se calcula el siguiente.
7. **Sin solapes:** si llega la hora mientras aún se está diciendo la anterior (o una prueba), se salta.
8. **La frase usa la hora del disparo**, truncada al minuto (10:15:01 → "las diez y quince").
9. **Doble chequeo:** justo antes de hablar se vuelve a comprobar `sonando`; si ya no suena, no habla.
10. `status.nextAnnouncementAt` refleja siempre el próximo objetivo; en el modo no alineado es `ahora + lo que falta` mientras suena y `null` en pausa.

### 5.2 Voz y ducking
- Motor `TextToSpeech` del sistema con `Locale("es")` (prefiere la variante del sistema si es español, p. ej. `es-PE`, luego `es-US`, luego `es-ES`). Si `voiceName` existe, se usa esa voz.
- Volumen: `Bundle` con `KEY_PARAM_VOLUME = voiceVolume`. Atributos de audio del TTS: `USAGE_ASSISTANCE_NAVIGATION_GUIDANCE`, `CONTENT_TYPE_SPEECH`.
- Ducking según 3.5: la frase pide `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`; la música baja a `musicDuckLevel` antes de que empiece la voz y vuelve en ≤ 500 ms después de que termina. La música **nunca se pausa** por un anuncio.
- El TTS se inicializa en `start()` y se libera (`shutdown()`) en `stop()`. Si al iniciar no hay voz en español → `TtsState.NO_SPANISH_VOICE` y no se anuncia (no se usa otro idioma).
- Mientras el estado sea `NO_SPANISH_VOICE` o `ERROR`, cada vez que una pantalla de la app vuelve al frente se apaga el motor y se crea otro para volver a comprobar la voz (así se notan una voz o un motor instalados después). El estado no cambia hasta que el motor nuevo avisa. Con `READY` o `INITIALIZING` no se hace nada. El manifiesto declara `android.intent.action.TTS_SERVICE` en `<queries>` (necesario para ver los motores con `targetSdk` ≥ 30).

### 5.3 Frases (12 h, español)

La hora se dice **literalmente** ("Son las cuatro y cincuenta de la tarde"). Algunos minutos tienen además formas alternativas; en cada anuncio se elige **una al azar** entre las válidas, con la misma probabilidad. Todos los números van en palabras.

**Hora en palabras (12 h):** 1 una, 2 dos, 3 tres, 4 cuatro, 5 cinco, 6 seis, 7 siete, 8 ocho, 9 nueve, 10 diez, 11 once, 12 doce. La hora 0 y la 12 se dicen "doce".

**Forma literal** (vale para todos los minutos): `<Es la | Son las> <hora> <minutos> de la <franja>`
- "Es la una…" cuando la hora es 1; "Son las…" en el resto.
- Minuto 0 → "en punto"; minutos 1–59 → "y \<número\>" (uno, dos… quince… veintiuno… treinta… cincuenta y nueve). "Cuarto" **no** se usa en la forma literal: 3:15 es "las tres y quince".

**Formas alternativas** (se suman a la literal):

| Minuto | Alternativa | Ejemplo (15:xx / 16:xx) |
|---|---|---|
| 30 | "y media" | Son las tres y media de la tarde |
| 40–59 | "Faltan \<60 − minuto\> para \<las H+1 \| la una\>"; con 1 minuto: "Falta un minuto para…" | Faltan diez para las cinco de la tarde |
| 45 | también "Falta un cuarto para \<las H+1 \| la una\>" (es el **único** caso en que se usa "cuarto") | Falta un cuarto para las cinco de la tarde |

**Franja:**
- En la forma literal y en "y media", según la hora real.
- En las formas "Falta(n)… para", según la hora a la que se llega (H+1 en punto): 05:50 → "Faltan diez para las seis **de la mañana**".

| Hora | Franja |
|---|---|
| 00:00 exacto | frase única **"Es medianoche"** |
| 12:00 exacto | frase única **"Es mediodía"** |
| 00:01–05:59 | "de la madrugada" |
| 06:00–11:59 | "de la mañana" |
| 12:01–19:59 | "de la tarde" |
| 20:00–23:59 | "de la noche" |

Si la hora a la que se llega es 12:00 o 00:00, la forma "Falta(n)" dice "para el mediodía" o "para la medianoche", sin franja.

**Vectores de prueba (T3 DEBE tener un test por cada fila; el conjunto de frases debe ser exactamente este):**

| Hora | Frases válidas |
|---|---|
| 00:00 | Es medianoche |
| 00:15 | Son las doce y quince de la madrugada |
| 00:30 | Son las doce y treinta de la madrugada · Son las doce y media de la madrugada |
| 00:45 | Son las doce y cuarenta y cinco de la madrugada · Faltan quince para la una de la madrugada · Falta un cuarto para la una de la madrugada |
| 01:00 | Es la una en punto de la madrugada |
| 01:01 | Es la una y uno de la madrugada |
| 05:50 | Son las cinco y cincuenta de la madrugada · Faltan diez para las seis de la mañana |
| 06:00 | Son las seis en punto de la mañana |
| 09:21 | Son las nueve y veintiuno de la mañana |
| 10:39 | Son las diez y treinta y nueve de la mañana |
| 10:40 | Son las diez y cuarenta de la mañana · Faltan veinte para las once de la mañana |
| 11:45 | Son las once y cuarenta y cinco de la mañana · Faltan quince para el mediodía · Falta un cuarto para el mediodía |
| 11:59 | Son las once y cincuenta y nueve de la mañana · Falta un minuto para el mediodía |
| 12:00 | Es mediodía |
| 12:01 | Son las doce y uno de la tarde |
| 12:50 | Son las doce y cincuenta de la tarde · Faltan diez para la una de la tarde |
| 13:30 | Es la una y treinta de la tarde · Es la una y media de la tarde |
| 15:15 | Son las tres y quince de la tarde |
| 15:30 | Son las tres y treinta de la tarde · Son las tres y media de la tarde |
| 16:50 | Son las cuatro y cincuenta de la tarde · Faltan diez para las cinco de la tarde |
| 19:45 | Son las siete y cuarenta y cinco de la tarde · Faltan quince para las ocho de la noche · Falta un cuarto para las ocho de la noche |
| 20:00 | Son las ocho en punto de la noche |
| 23:39 | Son las once y treinta y nueve de la noche |
| 23:55 | Son las once y cincuenta y cinco de la noche · Faltan cinco para la medianoche |

Funciones puras en `timeannouncer/TimePhrase.kt`:
```kotlin
/** Todas las frases válidas para esa hora (truncada al minuto). La primera es siempre la literal. */
fun timePhrases(time: LocalTime): List<String>
/** Una de timePhrases(time), elegida con `random` (inyectable para tests). */
fun timePhrase(time: LocalTime, random: Random = Random.Default): String
```

### 5.4 Ajustes en DataStore

| Clave | Tipo | Defecto | Rango / validación |
|---|---|---|---|
| `announcer_enabled` | Boolean | `false` | |
| `announcer_interval_min` | Int | `30` | 1..180 en todos los builds (v1.1); se recorta al guardar y al leer |
| `announcer_align` | Boolean | `true` | |
| `announcer_voice_volume` | Float | `1.0` | 0.1..1.0 |
| `announcer_duck_level` | Float | `0.3` | 0.1..0.8 |
| `announcer_voice_name` | String? | ausente (= voz por defecto) | si la voz ya no existe, se usa la por defecto |
| `theme_mode` | String (`ThemeMode.name`) | `SYSTEM` | valor desconocido → `SYSTEM` |
| `app_palette` | String (`AppPalette.name`) | `COBRE` | valor desconocido → `COBRE` |
| `song_sort` | String (`SongSort.name`) | `TITLE` | valor desconocido → `TITLE` |
| `excluded_folders` | Set\<String\> | vacío | |

### 5.5 Criterios de aceptación de Decir la hora
- **CA-T.1** `timePhrases` devuelve exactamente el conjunto de frases de cada fila de la tabla 5.3, y `timePhrase` con un `Random` fijo devuelve siempre una de ellas; a lo largo de varios anuncios aparecen todas las variantes.
- **CA-T.2** Alineado, intervalo 15, sonando desde 10:07 → anuncios a las 10:15, 10:30 y 10:45.
- **CA-T.3** Alineado: pausa a las 10:20 y reanuda a las 10:50 → no habla a las 10:30 ni a las 10:45; el siguiente es a las 11:00.
- **CA-T.4** No alineado, intervalo 30: suena 20 min, pausa 1 h, suena 10 min → habla una sola vez, al completar los 30 min de música.
- **CA-T.5** Con la música en pausa no habla nunca, ni con el intervalo vencido.
- **CA-T.6** Saltar de canción o buscar dentro de ella no cambia `nextAnnouncementAt`.
- **CA-T.7** Desactivar el interruptor cancela el próximo anuncio en ≤ 1 s (`nextAnnouncementAt == null`).
- **CA-T.8** Mientras habla, la música baja a `musicDuckLevel` sin pausarse y vuelve a su nivel en ≤ 500 ms al terminar.
- **CA-T.9** Con la pantalla apagada y la app en segundo plano, el anuncio llega a su hora (prueba manual con intervalo de 1 min).
- **CA-T.10** Una llamada entrante pausa la música (y por tanto los anuncios) y al colgar la reanuda solo si sonaba.
- **CA-T.11** Sin voz en español no habla, `ttsState == NO_SPANISH_VOICE` y la UI lo muestra (CA-9.5, CA-11.4).
- **CA-T.12** Un despertar con más de 60 s de retraso salta ese anuncio en vez de decir una hora vieja.

---

## 6. Criterios de aceptación del player (T2)

- **CA-R.1** `playSongs` reemplaza la cola y empieza a sonar desde `startIndex`.
- **CA-R.2** Con aleatorio activado, cada canción suena una vez antes de repetir (con repetir todo); desactivarlo vuelve al orden original manteniendo la canción actual.
- **CA-R.3** `queue` está siempre en orden de reproducción y `currentIndex` apunta a la canción que suena (ver `media-playback-footguns › queue-index-vs-shuffle-space`).
- **CA-R.4** La música sigue con la app cerrada desde recientes mientras suena; al pausar y quitar la app, el servicio termina.
- **CA-R.5** Foco de audio según la tabla de 3.5 (otra app de música → pausa definitiva; aviso de GPS → baja y sube).
- **CA-R.6** `PlaybackStatusSource.isPlaying` cambia en ≤ 200 ms tras play/pausa.
- **CA-R.7** `PlaybackService` llama a `TimeAnnouncer.start()` en `onCreate` y a `stop()` en `onDestroy`.
- **CA-R.8** Un archivo que falla al cargar se salta con Snackbar/aviso y no detiene la cola.

## 7. Criterios de aceptación de biblioteca y playlists (T4)

- **CA-L.1** Lee de MediaStore solo `IS_MUSIC != 0` y duración ≥ 10 s.
- **CA-L.2** Los Flow se reemiten al añadir o borrar un archivo de audio (ContentObserver) sin reiniciar la app.
- **CA-L.3** Carpetas excluidas filtran en todos los métodos (API 29+ por `RELATIVE_PATH`; 26–28 derivado de `DATA`).
- **CA-L.4** `search` ignora mayúsculas y tildes y busca en título, artista y álbum.
- **CA-L.5** `getSongsByIds` respeta el orden y omite ids inexistentes.
- **CA-L.6** Room: `create`, `rename`, `delete`, `addSongs` (sin duplicados), `insertSong`, `removeSong` y `moveSong` mantienen posiciones contiguas 0..n‑1; `updatedAt` cambia en cada modificación.
- **CA-L.7** Borrar una playlist borra sus entradas (FK con `ON DELETE CASCADE`).
- **CA-L.8** Esquema Room exportado (`room.schemaLocation`) con versión 1.

## 8. Calidad general

- **CA-Q.1** `./gradlew assembleDebug test lintDebug` pasa sin errores (y en el CI de GitHub Actions).
- **CA-Q.2** Sin `GlobalScope`, sin `runBlocking` en código de la app, sin `!!` sobre datos de MediaStore.
- **CA-Q.3** Sin código comentado, TODOs sin dueño ni clases sin uso. Los fakes de `core/fake` se aceptan porque los usan previews y tests.
- **CA-Q.4** El APK de release se construye con `./gradlew assembleRelease` y la firma local (PLAN › Fase 4).
- **CA-Q.5** *(v1.1.1)* `versionCode 3` y `versionName "1.1.1"`. Acerca de muestra 1.1.1. El APK release se firma con la misma llave (la huella de `docs/RELEASE.md`), así que se instala encima de la 1.1.0 (y de la 1.0.0) y conserva las playlists y los ajustes. En la v1.1 era `versionCode 2` y `versionName "1.1.0"`.

## Añadido después de la v1

- **Notificación:** botones −10 s y +10 s en las ranuras secundarias de Media3. En Android 13+ el reproductor del sistema decide dónde dibujarlos.
- **Mini-reproductor:** el título que no cabe se desplaza en bucle.
- **Temporizador de apagado:** 15, 30 o 60 min desde el reproductor; al cumplirse pausa la música.
- **Seguir donde quedé:** al abrir la app se reponen en pausa la cola, la canción, el minuto, el aleatorio y la repetición.

- **Vista de lista:** el reproductor dice de dónde viene la cola (playlist, álbum, artista, canciones, búsqueda) y un botón cambia la carátula por la cola, que se puede reordenar y recortar sin cambiar la playlist guardada.
- **Deslizar:** la carátula y el mini-reproductor pasan de canción deslizando a los lados.
- **Favoritas:** el corazón agrega o quita la canción de la playlist «Favoritas».
- **Más escuchadas y Recientes:** listas automáticas de hasta 50 canciones; una reproducción cuenta a los 30 s o a la mitad.
- **Color de carátula:** el fondo del reproductor se tiñe con el color de la imagen.
