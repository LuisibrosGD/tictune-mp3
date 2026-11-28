# TicTune · Plan de tareas

Lo mantiene el Auditor (Claude Opus). Antes de trabajar, cada agente relee `docs/PLAN.md`, `docs/SPEC.md` y `docs/STATUS.md`.

## 0. Orden y dependencias

```
Fase 1  SPEC + PLAN (Claude) ──► el dueño aprueba
Fase 2  Figma (Command Code) ──► Claude audita ──► el dueño aprueba
Fase 3a T1 Base (Qoder, hecha)
Fase 3b T2 Player (Antigravity)  ∥  T4 Biblioteca + playlists (Command Code)   ← dependen de T1
Fase 3c T3 TimeAnnouncer (Command Code)  ∥  T5 UI (Claude Sonnet)             ← dependen de T2 y T4
Fase 4  Auditoría final (Claude) + firma del APK (Command Code) + prueba del dueño
v1.1    A Intervalo + versión (Sonnet)  ∥  B UI (Sonnet) ──► release 1.1.0   ← ver §5
```

- **Equipo desde el 2026-11-27:** Qoder sale del equipo. Antigravity hace T2 y luego T5; Command Code hace T4 y luego T3 y la firma del APK. Cada uno empieza su tarea de 3c cuando termina la de 3b y se cumplen las dependencias.
- **Equipo de la v1.1 (desde el 2026-11-27):** Claude Sonnet 5.5 escribe todo el código y Claude Opus 5.5 planifica y audita, los dos con esfuerzo medio. Command Code, Antigravity y Qoder salen del equipo. Ver §5.
- **Cambio del 2026-11-27 (Fase 3c):** Antigravity se queda sin cuota unos 7 días. Claude Sonnet 5.5 (`claude-sonnet-5-5`, esfuerzo medio), que ya hizo los arreglos de la ronda 2 de T2, ejecuta T5. Reparto de la 3c: T3 Command Code, T5 Claude Sonnet. Claude Opus sigue solo planificando y auditando.

- Una subfase arranca solo cuando todas sus dependencias están **mergeadas en `main`**.
- En 3c, si T3 y T5 terminan a la vez, se mergea primero T3; T5 hace rebase sobre `main` antes de su merge.
- Gracias al andamiaje de T1 (fakes enlazados por Hilt), T2, T4, T3 y T5 compilan y se pueden probar aunque las demás tareas no estén mergeadas.

## 1. Reglas comunes para todos los ejecutores

1. Trabaja en tu propio workspace, en la rama indicada, creada desde `main` actualizado. Commits pequeños con mensajes en español (`feat(player): …`, `test(timeannouncer): …`).
2. Toca **solo** los archivos de tu tabla "Suyos". Para algo de la lista "No tocar", pídelo en el PR.
3. Los contratos de `core/model` y `core/contract` son fijos. Si uno no te alcanza, para y pregúntale al coordinador; no lo cambies.
4. Usa las skills indicadas (`docs/AGENTS-SKILLS.md`). Para lógica con reglas (temporizador, frases, repositorios, cola), trabaja con TDD: test primero.
5. Antes de abrir el PR, en la raíz del repo:
   - Windows: `.\gradlew.bat assembleDebug test lintDebug`
   - Unix: `./gradlew assembleDebug test lintDebug`
   Todo en verde, con los tests que pide la tarea.
6. Abre el PR a `main` con `gh pr create`. Cuerpo del PR:
   - qué hace y qué criterios de aceptación (CA-x.y) cubre;
   - cómo se probó (comandos y tests);
   - **qué debe probar el dueño** en su teléfono: lista corta de CA-x.y con los pasos para comprobar cada uno;
   - ruta del APK debug (`app/build/outputs/apk/debug/app-debug.apk`) y el enlace al artefacto del CI;
   - lo que quedó pendiente o las dudas.
7. Eres dueño del PR hasta que el Auditor lo aprueba: corriges sus CAMBIOS en la misma rama (máximo 2 rondas; después decide el dueño). Nunca mergeas tú.
8. **Sin coautores:** ningún commit lleva líneas `Co-Authored-By:` ni otra atribución de agentes o herramientas (Claude, Qoder, Command Code, Antigravity u otros), y el cuerpo del PR no lleva firmas tipo "Generated with…". Si tu herramienta las añade sola, desactívalo o quítalas antes del push (`git commit --amend` o rebase de tu propia rama).
9. **Sin emulador:** los agentes no prueban en emulador ni en dispositivo. Su verificación es el build, los tests unitarios (JVM y Robolectric) y lint. La prueba manual la hace el dueño en su teléfono con el APK del PR (artefacto del CI) y dice qué falta; eso se corrige en la misma rama, igual que los CAMBIOS del Auditor.

---

## 2. Tareas

### T1 · Base — Qoder (hecha) · rama `feat/T1-base`
**Depende de:** Fase 2 aprobada (necesita las variables de color de Cobre y la página Paletas de Figma).
**Skills:** `android-development`, `tdd` (para `SettingsRepository`), `mobile-android-design` (tema).

**Suyos:** raíz Gradle (`settings.gradle.kts`, `build.gradle.kts`, `gradle/`, `gradlew*`), `app/build.gradle.kts`, `app/proguard-rules.pro`, `AndroidManifest.xml`, `TicTuneApplication.kt`, `MainActivity.kt`, `core/**`, `.github/workflows/android.yml`, recursos iniciales (`res/values/strings.xml`, `themes.xml`, iconos de launcher, `ic_notification`) y el **andamiaje** de la tabla de abajo.
**No tocar:** `docs/**`.

**Pasos**
1. Proyecto Android con `:app`, catálogo de versiones con **todas** las dependencias de SPEC §2 (también las que usarán T2–T5), KSP, Hilt, Compose, Room con `room.schemaLocation = $projectDir/schemas`, `compileSdk`/`targetSdk` según SPEC §2, `minSdk 26`, `namespace`/`applicationId` `app.tictune`, `buildConfig = true`.
2. Manifiesto completo según SPEC §2.1 (permisos y el `<service>` de `PlaybackService`).
3. `core/model` y `core/contract` copiados **literalmente** de SPEC §3.3 y §3.4.
4. `core/fake`: `FakeSettingsRepository`, `FakeLibraryRepository` (≈30 canciones, 5 álbumes, 4 artistas de ejemplo), `FakePlaylistRepository`, `FakePlayerController`, `FakePlaybackStatusSource`, `FakeTimeAnnouncer`. Todos en memoria y con `MutableStateFlow`.
5. `core/settings/DataStoreSettingsRepository` con las claves, defectos y recortes de SPEC §5.4 (incluida `app_palette`) (intervalo mínimo 1 si `BuildConfig.DEBUG`, si no 5). Tests con Robolectric o DataStore en un directorio temporal.
6. `core/permissions/AudioPermission`: `fun audioPermission(sdkInt: Int): String` y `fun needsNotificationPermission(sdkInt: Int): Boolean`, con tests.
7. `core/di`: `DataStore<Preferences>`, `Clock` (`Clock.systemDefaultZone()`), `@IoDispatcher`.
8. Andamiaje (archivos que **pasan al dueño del paquete** al mergear T1):

   | Archivo | Enlaza | Dueño después |
   |---|---|---|
   | `player/di/PlayerModule.kt` | `PlayerController` → `FakePlayerController`, `PlaybackStatusSource` → `FakePlaybackStatusSource` | T2 |
   | `player/PlaybackService.kt` | `MediaSessionService` mínimo con un ExoPlayer y su `MediaSession` | T2 |
   | `timeannouncer/di/TimeAnnouncerModule.kt` | `TimeAnnouncer` → `FakeTimeAnnouncer` | T3 |
   | `library/di/LibraryModule.kt` | `LibraryRepository` → `FakeLibraryRepository` | T4 |
   | `playlists/di/PlaylistsModule.kt` | `PlaylistRepository` → `FakePlaylistRepository` | T4 |

9. `ui/` mínimo (después pasa a T5):
   - `ui/theme`: `TicTuneTheme(palette: AppPalette, themeMode: ThemeMode, content)` con los **6 esquemas de color** (Cobre, Menta e Índigo × claro/oscuro). Cobre sale de las variables de Figma (colección "TicTune / Color", modos Claro y Oscuro); Menta e Índigo salen de los hex de la página Paletas (nodos `16:2` y `16:344`; Cobre es `13:2`). Más `fun colorSchemeFor(palette: AppPalette, dark: Boolean): ColorScheme` para que T5 dibuje las muestras del selector. Tipografía M3, **sin** color dinámico.
   - `MainActivity` lee `settings` y pasa `palette` y `themeMode` al tema, así un cambio se aplica al instante.
   - `ui/navigation/Routes.kt` con las rutas de SPEC §4.1, `TicTuneApp` con `Scaffold` + `NavigationBar` de 4 pestañas + pantallas de relleno con su nombre, y un P1 funcional básico (pide permisos y navega).
10. `.github/workflows/android.yml`: en cada PR y push a `main`, JDK 17, `./gradlew assembleDebug test lintDebug`, y sube `app-debug.apk` como artefacto.
11. Icono de launcher adaptativo (desde el Figma si existe; si no, uno simple con la paleta Cobre) e `ic_notification` monocromo.

**Verificación**
- `.\gradlew.bat assembleDebug test lintDebug` en verde, y el CI en verde en el PR.
- Tests: `DataStoreSettingsRepositoryTest` (defectos, recortes, persistencia, valores desconocidos, incluida `app_palette` → `COBRE`) y `AudioPermissionTest` (API 26, 32, 33, 34).
- Manual en emulador API 34: arranca, pide permisos (CA-1.1 a CA-1.4), se ven las 4 pestañas con relleno, tema claro/oscuro según el sistema, y las 3 paletas se ven bien al cambiar `palette` en `FakeSettingsRepository` o en DataStore.

---

### T2 · Player — Antigravity · rama `feat/T2-player`
**Depende de:** T1. **Paralela con:** T4.
**Skills:** `android-development`, `media-playback-footguns`, `tdd`.

**Suyos:** `player/**`, `res/values/strings_player.xml`, tests en `test/.../player/**`, y una pantalla de depuración opcional en `app/src/debug/java/app/tictune/player/**` (no entra al APK release).
**No tocar:** `core/**`, `ui/**`, `library/**`, `playlists/**`, `timeannouncer/**`, manifiesto y Gradle.

**Pasos**
1. `player/PlaybackEngine` (`@Singleton`): crea y es dueño del ExoPlayer (atributos, `handleAudioFocus = false`, becoming noisy, `WAKE_MODE_LOCAL`, SPEC §3.5). Implementa `PlaybackStatusSource`.
2. `player/AudioFocusController`: única petición de foco del proceso, tabla de SPEC §3.5, atenuación a `announcer.musicDuckLevel` (leído de `SettingsRepository`) en una línea de ganancia propia con rampa de ~200 ms. Toda orden de reproducir pasa por aquí (envolver el player con un `ForwardingPlayer` o escuchar `onPlayWhenReadyChanged`).
3. `player/PlaybackService`: `MediaSessionService` con la `MediaSession` del engine, `DefaultMediaNotificationProvider` (icono `ic_notification`), `setSessionActivity` a `MainActivity` con `open_player = true`, `TimeAnnouncer.start()`/`stop()` (CA-R.7), `onTaskRemoved` que para el servicio si no suena (CA-R.4).
4. `player/MediaItemMapper`: `Song` ↔ `MediaItem` (mediaId = id, metadatos y `artworkUri`; `Song` se reconstruye desde los extras).
5. `player/MediaControllerPlayerController`: implementa `PlayerController` con `MediaController` (conexión asíncrona, órdenes en cola hasta conectar), `playbackState` con sondeo de posición cada 500 ms solo mientras suena, `queue` en orden de reproducción con aleatorio (ver skill: `queue-index-vs-shuffle-space`, `custom-shuffle-order`).
6. Cambiar `player/di/PlayerModule.kt` a las implementaciones reales.

**Verificación**
- `.\gradlew.bat assembleDebug test lintDebug` en verde.
- Tests JVM: `MediaItemMapperTest`, lógica de cola/aleatorio/índices (CA-R.2, CA-R.3), `skipToPrevious` con el umbral de 3 s, `AudioFocusController` con un `AudioManager` falso (los 4 casos de la tabla).
- Prueba del dueño (APK debug del PR): CA-R.1 a CA-R.8 y CA-13.1 a CA-13.5. Como la UI real aún no existe, el PR trae la pantalla de depuración **solo en `src/debug`** para que el dueño pueda reproducir, pausar, saltar y cambiar la cola; no se deja nada en `ui/`. El PR explica cómo abrirla.

---

### T3 · TimeAnnouncer — Command Code · rama `feat/T3-time-announcer`
**Depende de:** T2 (y T1). **Paralela con:** T5.
**Skills:** `android-development`, `media-playback-footguns`, `tdd`.

**Suyos:** `timeannouncer/**`, `res/values/strings_timeannouncer.xml`, tests en `test/.../timeannouncer/**`, y una pantalla de depuración opcional en `app/src/debug/java/app/tictune/timeannouncer/**` (no entra al APK release).
**No tocar:** todo lo demás.

**Pasos (TDD: test primero en 1–3)**
1. `TimePhrase.kt`: `timePhrases(time)` y `timePhrase(time, random)` con las reglas y **todos** los vectores de SPEC §5.3 (hora literal, "y media", "Faltan N para…", "Falta un cuarto para…").
2. `AnnouncementSchedule.kt` (puro): siguiente objetivo alineado `nextAligned(now: LocalDateTime, intervalMin: Int): LocalDateTime` y la cuenta de minutos de música del modo no alineado.
3. `AnnouncerScheduler`: corrutina que combina `SettingsRepository.settings` y `PlaybackStatusSource.isPlaying`, aplica las reglas 1–10 de SPEC §5.1 con `Clock` inyectado, espera máximo 30 s seguidos y publica `status`.
4. `TtsSpeaker`: inicializa `TextToSpeech`, elige la voz (SPEC §5.2), expone `voices` y `ttsState`, pide `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`, habla con `KEY_PARAM_VOLUME` y abandona el foco en `onDone`/`onError`/`onStop`/15 s.
5. `DefaultTimeAnnouncer` (`@Singleton`): une 3 y 4; `start()`/`stop()`, `speakTest()`.
6. Cambiar `timeannouncer/di/TimeAnnouncerModule.kt` a `DefaultTimeAnnouncer`.

**Verificación**
- `.\gradlew.bat assembleDebug test lintDebug` en verde.
- Tests (con `TestScope` y un `Clock` controlado): `TimePhraseTest` (las 24 filas de SPEC §5.3, CA-T.1), `AnnouncementScheduleTest` y `AnnouncerSchedulerTest` cubriendo CA-T.2 a CA-T.7 y CA-T.12 ("siguiente anuncio", "frases de 12 h" y "no habla en pausa" del plan son obligatorios).
- Prueba del dueño con intervalo de 1 min en debug: dice la hora, la música baja y vuelve (CA-T.8), en pausa no habla, con la pantalla bloqueada sigue (CA-T.9), una llamada real pausa y reanuda (CA-T.10). Si T5 aún no está en `main`, el PR trae la pantalla de depuración para activar el anuncio y fijar el intervalo; si no, el dueño lo prueba desde P11.

---

### T4 · Biblioteca y playlists — Command Code · rama `feat/T4-library-playlists`
**Depende de:** T1 (y la Fase 2 terminada, porque Command Code hace el Figma). **Paralela con:** T2.
**Skills:** `android-data-layer`, `tdd`.

**Suyos:** `library/**`, `playlists/**`, `app/schemas/**`, `res/values/strings_library.xml`, tests en `test/.../library/**` y `test/.../playlists/**`.
**No tocar:** todo lo demás.

**Pasos (TDD)**
1. `library/MediaStoreDataSource`: consultas a `MediaStore.Audio` (CA-L.1), carpeta por `RELATIVE_PATH` (29+) o `DATA` (26–28), `artworkUri` según SPEC §3.5, `ContentObserver` como `callbackFlow`.
2. `library/MediaStoreLibraryRepository`: implementa `LibraryRepository` combinando la fuente con `excludedFolders` de `SettingsRepository`; agrupa álbumes y artistas; `search` con normalización de tildes (`java.text.Normalizer`); `rescan` con `MediaScannerConnection` sobre `Environment.DIRECTORY_MUSIC` y `scanState`. Sin permiso, listas vacías.
3. `playlists/`: `TicTuneDatabase` (Room v1, esquema exportado), entidades `PlaylistEntity(id, name, createdAt, updatedAt)` y `PlaylistEntryEntity(playlistId, songId, position)` con PK `(playlistId, songId)` y FK en cascada, `PlaylistDao` con transacciones para mover/insertar/quitar.
4. `playlists/RoomPlaylistRepository`: implementa `PlaylistRepository`; `observePlaylistSongs` resuelve ids con `LibraryRepository.getSongsByIds`.
5. Cambiar `library/di/LibraryModule.kt` y `playlists/di/PlaylistsModule.kt` a las implementaciones reales.

**Verificación**
- `.\gradlew.bat assembleDebug test lintDebug` en verde.
- Tests: DAO y repositorio de playlists con Room en memoria vía Robolectric (CA-L.6, CA-L.7), mapeo de cursores con un `MatrixCursor` y filtros de carpetas (CA-L.3), normalización de búsqueda (CA-L.4), `getSongsByIds` (CA-L.5).
- Prueba del dueño: CA-L.2 (añadir o borrar una canción en el teléfono y ver que la lista cambia sin reiniciar). Sin pantallas reales hasta T5, se prueba cuando T5 esté en `main`; lo que falte se corrige en una rama `fix/T4-…`.

---

### T5 · UI — Claude Sonnet · rama `feat/T5-ui`
**Depende de:** T2 y T4 (y T1). **Paralela con:** T3.
**Skills:** `mobile-android-design`, `android-development`.

**Suyos:** `ui/**`, `res/values/strings.xml`, `res/values/themes.xml`, drawables de UI, tests en `test/.../ui/**`.
**No tocar:** `core/**`, `player/**`, `timeannouncer/**`, `library/**`, `playlists/**`, manifiesto, Gradle.

**Pasos**
1. Repasar el Figma aprobado (frames `NN Nombre / Estado / Tema`) y ajustar `ui/theme` a los tokens finales.
2. Componentes reutilizables en `ui/components`: fila de canción, carátula con marcador, mini‑player, chip del reloj, estados vacíos, bottom sheet de playlists.
3. Pantallas P1 a P12 (SPEC §4.2), cada una con `XRoute` (con `hiltViewModel()`), `XScreen` sin estado, `XViewModel` y `XUiState` sellado. Previews claro/oscuro con los fakes de `core/fake`.
   - P12 incluye el selector **Paleta** (SPEC §4.2, CA-12.4): llama a `setPalette()` y dibuja la muestra de cada opción con `colorSchemeFor()`.
4. Navegación completa (SPEC §4.1), extra `open_player` de la notificación, mini‑player sobre la `NavigationBar`, `rescan()` al conceder permiso, recomprobación del permiso en `ON_RESUME`.
5. Hasta que T3 esté en `main`, el indicador del reloj y P11 funcionan contra `FakeTimeAnnouncer`; antes del merge, rebase sobre `main` y tests en verde con el real enlazado.

**Verificación**
- `.\gradlew.bat assembleDebug test lintDebug` en verde.
- Tests: ViewModels con fakes y Turbine (al menos Canciones, Playlist detalle, Buscar con debounce CA-7.2, Reproductor, Ajustes › Decir la hora); 3+ tests de Compose con Robolectric (estado vacío de Canciones, textos del indicador del reloj CA-9.5, Crear deshabilitado con nombre en blanco CA-5.2).
- Test de ViewModel de Ajustes generales: elegir una paleta llama a `setPalette()` y el estado la refleja.
- Prueba del dueño: recorre los criterios CA-1 a CA-12 y CA-G en tema claro y oscuro con Cobre, con Menta e Índigo en las pantallas principales, y manda capturas de lo que no coincida con el Figma. El PR lista qué pantallas y estados revisar y los ids de sus frames (STATUS, "Figma · ids para T1 y T5").

---

### Fase 4 · Firma del APK — Command Code · rama `feat/release-signing`
**Depende de:** T1–T5 mergeadas y auditoría final sin bloqueos.

**Suyos:** `app/build.gradle.kts` (solo el bloque `signingConfigs` y `buildTypes.release`), `keystore.properties.example`, sección "Release" del `README.md`.

**Pasos**
1. Generar un keystore **local** fuera del repo (`keytool -genkeypair …`) y `keystore.properties` (ya ignorado en `.gitignore`).
2. `signingConfigs.release` lee `keystore.properties` si existe; si no existe, el release queda sin firmar y el build no falla.
3. `isMinifyEnabled = true` y `isShrinkResources = true` con las reglas de keep que hagan falta (Media3, Room y Hilt ya traen las suyas).
4. Documentar en el README cómo se genera y respalda el keystore.

**Verificación:** `.\gradlew.bat assembleRelease` genera `app/build/outputs/apk/release/app-release.apk` firmado (`apksigner verify --print-certs`); Claude lo vuelve a correr en la auditoría final. Después el dueño instala el APK release en su teléfono (desinstalando antes el debug, porque la firma es distinta), recorre la app completa y dice qué falta.

---

## 3. Auditoría de PR (Claude)

### 3.1 Checklist fija
Cada punto se marca ✅, ❌ o N/A con su evidencia (archivo:línea, salida de comando o captura).

1. **SPEC y criterios:** el PR cubre los CA-x.y de su tarea; cada uno tiene test automático o está en la lista "qué debe probar el dueño" del cuerpo del PR, con sus pasos.
2. **Figma:** las pantallas tocadas coinciden con su frame (colores por token, tipografía, espaciado, iconos, estados claro/oscuro). Se compara con `get_screenshot` del frame frente a las capturas que manda el dueño de su prueba; si no hay capturas, se revisa el código de la pantalla contra el frame.
3. **Build y tests:** `.\gradlew.bat assembleDebug test lintDebug` en verde en local del Auditor y en el CI; los tests nuevos fallarían si se rompe la lógica (no son triviales).
4. **Archivos ajenos:** `git diff --name-only main...` solo contiene archivos de la tabla "Suyos" de la tarea; los contratos no cambiaron.
5. **Sin código muerto:** nada comentado, sin clases ni funciones sin uso, sin TODOs sin dueño, sin logs de depuración ruidosos.
6. **Permisos y ciclo de vida:** permisos según SPEC §2.1; nada de trabajo en el hilo principal; corrutinas en scopes con ciclo de vida (`viewModelScope`, scope del servicio); recursos liberados (TTS, player, observers); `collectAsStateWithLifecycle` en la UI.
7. **Arquitectura:** la UI solo usa `core/contract`; flujo unidireccional; Hilt en el paquete del dueño; sin dependencias nuevas sin aprobar.
8. **Sin coautores:** `git log --format=%B origin/main..HEAD | grep -i -E "co-authored-by|generated with"` no devuelve nada, y el cuerpo del PR tampoco tiene firmas de agentes.

### 3.2 Formato del veredicto
Se publica como comentario en el PR (`gh pr review --comment` o `gh pr comment`) y se reporta al coordinador:

```
## Auditoría Tn · <título del PR>
Veredicto: APROBADO | CAMBIOS
Ronda: 1 de 2

Checklist
1 SPEC y criterios ...... ✅ | ❌ (detalle)
2 Figma .................. ✅ | ❌ | N/A
3 Build y tests .......... ✅ (comando y resultado)
4 Archivos ajenos ........ ✅ | ❌
5 Código muerto .......... ✅ | ❌
6 Permisos y ciclo de vida ✅ | ❌
7 Arquitectura ........... ✅ | ❌

Cambios requeridos (solo si CAMBIOS)
1. <archivo:línea> — <qué está mal> → <qué debe quedar>. (CA-x.y)
2. ...

Observaciones no bloqueantes
- ...
```

APROBADO = ningún ❌ en la checklist. Cualquier ❌ = CAMBIOS con una lista numerada y concreta. El Auditor actualiza `docs/STATUS.md` en cada veredicto.

### 3.3 Prueba del dueño
Con el APROBADO, el dueño prueba el APK del PR en su teléfono. Si dice que algo falta o falla, el ejecutor lo corrige en la misma rama y el Auditor revisa solo ese arreglo (checklist §3.1 sobre el diff nuevo) antes del merge. Lo que solo se puede probar con pantallas reales (T4, y T2/T3 sin pantalla de depuración) se prueba cuando T5 esté en `main`, y se corrige en una rama `fix/Tn-…` con su propio PR.

---

## 4. Encargo de la Fase 2 · Figma — Command Code

**Archivo:** https://www.figma.com/design/KnW6xrlkxDpx70dK54zwra (file key `KnW6xrlkxDpx70dK54zwra`).
**Skills:** `figma-generate-design`, `mobile-android-design`. Material 3, iconos Material Symbols Rounded, tipografía Roboto (escala tipográfica M3).

### Paso A · Página "Paletas" — **hecho**
Resultado: Cobre (nodo `13:2`), Menta (`16:2`) e Índigo (`16:344`). **Decisión del dueño:** las 3 van dentro de la app y el usuario elige en Ajustes (por defecto Cobre). El Figma se diseña **solo con Cobre**; la página Paletas queda como fuente de los hex de Menta e Índigo para T1, así que no se borra ni se cambia.

Encargo original:
- 3 paletas con personalidad distinta y un nombre corto cada una. Cada paleta en **modo claro y oscuro**.
- Por paleta y modo, los roles de color M3: `primary`, `onPrimary`, `primaryContainer`, `onPrimaryContainer`, `secondary`, `onSecondary`, `secondaryContainer`, `onSecondaryContainer`, `tertiary`, `onTertiary`, `tertiaryContainer`, `onTertiaryContainer`, `error`, `onError`, `errorContainer`, `onErrorContainer`, `surface`, `onSurface`, `surfaceVariant`, `onSurfaceVariant`, `surfaceContainerLowest`, `surfaceContainerLow`, `surfaceContainer`, `surfaceContainerHigh`, `surfaceContainerHighest`, `outline`, `outlineVariant`, `inverseSurface`, `inverseOnSurface`, `inversePrimary`, `scrim`. Con su hex visible.
- Contraste mínimo WCAG AA (4.5:1 texto normal) en cada par `on*`/fondo.
- Junto a cada paleta, una muestra pequeña: mini‑player y una fila de canción en claro y oscuro.
- Al terminar el paso A, reporta y **espera** la decisión del dueño.

### Paso B · Sistema y pantallas (solo con Cobre)
1. **Variables:** colección "TicTune / Color" con modos `Claro` y `Oscuro` y los roles de arriba, con los valores de **Cobre** de la página Paletas. Los frames usan variables, no hex sueltos. Menta e Índigo **no** llevan variables ni pantallas.
2. **Página "Componentes":** barra superior, `NavigationBar` de 4 pestañas, fila de canción (normal, sonando, con ⋮), tarjeta de álbum, fila de artista, fila de playlist, mini‑player, controles del reproductor (aleatorio y repetir en sus estados), chip del reloj (4 estados de CA-9.5), bottom sheet, diálogo, estados vacíos, icono de la app (adaptativo: fondo + primer plano).
3. **Páginas "Pantallas · Claro" y "Pantallas · Oscuro"**, con la paleta **Cobre**: frames de 360 × 800 nombrados `NN Nombre / Estado / Tema` (p. ej. `02 Canciones / Normal / Claro`):
   - Claro: P1 a P13 completas, incluidos los detalles de álbum, artista y playlist (con su modo edición) y la pantalla de carpetas excluidas. P12 muestra el selector **Paleta** junto a Tema: Cobre / Menta / Índigo, cada una con su muestra de color tomada de la página Paletas.
   - Oscuro: como mínimo P2, P8 (dentro de P2), P9 y P11.
4. **Página "Estados":** biblioteca vacía, cargando, permiso denegado, búsqueda sin resultados, playlist vacía y sin voz en español.
5. Textos reales en español de SPEC §4.2 (no lorem ipsum), datos de ejemplo verosímiles.

**Entrega:** reporta los nombres e ids de nodo de cada página y frame. El Auditor audita con la checklist §3.1 (puntos 1, 2 y 5 aplican) y anota los ids en `docs/STATUS.md` para T1 y T5.

---

## 5. v1.1 · Cambios pedidos por el dueño tras probar la 1.0.0

Qué cambia: SPEC, párrafo «v1.1» del principio y los CA marcados *(v1.1)*. Equipo desde el 2026-11-27: **Claude Sonnet 5.5** (`claude-sonnet-5-5`, esfuerzo medio) escribe todo el código; **Claude Opus 5.5** (`claude-opus-5-5`, esfuerzo medio) planifica y audita (`docs/AGENTS-SKILLS.md`). Command Code, Antigravity y Qoder ya no están en el equipo.

```
A  feat/v1.1-intervalo (Sonnet A)  ∥  B  feat/v1.1-ui (Sonnet B)  ∥  docs/v1.1 (Claude Opus)   ← las tres desde main
Release 1.1.0: APK firmado (Sonnet A) ──► auditoría (Claude Opus) ──► prueba del dueño
```

- A y B empiezan a la vez desde `main` y no comparten archivos, salvo `res/values/strings.xml`, que se reparten por líneas (abajo).
- Se mergea primero la que se apruebe primero; la otra hace rebase sobre `main` y vuelve a pasar el build antes de su merge.
- Reglas del §1 (sin coautores ni firmas en commits y PRs, sin emulador, máximo 2 rondas) y checklist del §3.1, igual que en la v1. **Figma (punto 2):** el Figma no se actualiza para la v1.1. Lo que no cambia se sigue comparando con su frame; lo nuevo (círculo de la barra, barra contextual, filas marcadas) se audita contra Material 3 y los componentes y tokens que ya existen, y el frame de P9 con el botón Cola deja de valer en ese punto.

### A · Intervalo desde 1 minuto y versión 1.1.0 — Claude Sonnet · rama `feat/v1.1-intervalo`
**Cubre:** CA-11.5, CA-11.6, CA-Q.5 (y que CA-11.1, CA-11.3 y CA-T.2 a CA-T.7 sigan pasando).
**Skills:** `android-development`, `tdd`.

**Suyos:**
- `core/settings/DataStoreSettingsRepository.kt` y su test.
- `core/model/Models.kt`: **solo** el comentario de `intervalMinutes` (`// 1..180`). Excepción aprobada por el Auditor (SPEC §3.3); ninguna firma cambia.
- `ui/announcer/IntervalSheet.kt`, `ui/announcer/IntervalSteps.kt`, `ui/announcer/AnnouncerSettingsScreen.kt` (solo lo del intervalo) y sus tests en `test/.../ui/announcer/**`.
- `res/values/strings.xml`: **solo** las líneas `announcer_interval_*`.
- `app/build.gradle.kts`: **solo** `versionCode = 2` y `versionName = "1.1.0"`.

**No tocar:** el resto de `ui/**` (es de B), `core/contract`, `core/fake` (`FakeSettingsRepository` ya recorta a 1..180), `timeannouncer/**`, `player/**`, manifiesto, catálogo de versiones.

**Pasos (TDD: test primero)**
1. `DataStoreSettingsRepository`: quitar `minIntervalMinutes` y `BuildConfig.DEBUG`; recortar a `1..180` al guardar y al leer. Tests: 1 se guarda como 1, 0 → 1, 999 → 180, sin ramas por `BuildConfig.DEBUG`.
2. `IntervalSteps.kt`: serie 1–9 de 1 en 1 y 10–180 de 5 en 5; valor fuera de la serie → vecino (12: + 15, − 10); topes en 1 y 180. Tests de cada caso de CA-11.5.
3. `IntervalSheet.kt`: quitar `allowOneMinute` y el preset de 1 min; presets 15/30/60; KDoc actualizado. `AnnouncerSettingsScreen.kt` deja de pasar `BuildConfig.DEBUG`.
4. `strings.xml`: `announcer_interval_custom_range` → "Minutos (1–180)".
5. Comentario de `Models.kt` y versión 1.1.0 / 2.

**Verificación:** `.\gradlew.bat assembleDebug test lintDebug` en verde, y `.\gradlew.bat assembleRelease` compila. Prueba del dueño: en el APK del PR, Personalizado baja a 1 min; con 1 min, alineado y música sonando, dice la hora cada minuto en punto (CA-11.6, CA-T.9); Acerca de dice 1.1.0.

### B · Barra con círculo, sin Cola y selección múltiple — Claude Sonnet · rama `feat/v1.1-ui`
**Cubre:** CA-9.1, CA-9.7, CA-9.8, CA-6.1, CA-S.1 a CA-S.7 (y que CA-2.3, CA-3.3, CA-4.3, CA-5.3, CA-5.4, CA-6.2, CA-6.3, CA-7.3, CA-8.3 y CA-G.1 a CA-G.3 sigan pasando).
**Skills:** `mobile-android-design`, `android-development`, `tdd` (estado de la selección y textos del Snackbar).

**Suyos:** `ui/**` **salvo** `ui/announcer/**`; `res/values/strings.xml` **salvo** las líneas `announcer_interval_*`; drawables de UI; tests en `test/.../ui/**` salvo `ui/announcer/**`.
**No tocar:** `core/**`, `player/**`, `timeannouncer/**`, `library/**`, `playlists/**`, manifiesto, Gradle. El contrato `PlaylistRepository.addSongs(playlistId, songIds)` ya admite varias canciones: no hace falta cambiar nada fuera de `ui/`.

**Pasos**
1. **Círculo (P9):** la barra de progreso del reproductor completo muestra siempre el círculo (`ThinSlider` con `thumbVisible = true` o equivalente); estado local de arrastre que congela la posición del player mientras se arrastra; `seekTo` una vez en `onValueChangeFinished`; área táctil ≥ 48 dp, `contentDescription` "Posición de la canción", deshabilitada con duración 0. El mini‑player no cambia.
2. **Sin Cola:** quitar el botón de P9, la ruta `Queue`, su `composable` y `onQueue`, `ui/queue/**`, `test/.../ui/queue/**` y los textos `player_queue` y `queue_*`. Que no quede código muerto (componentes o funciones que solo usaba la cola). Los métodos de cola de `PlayerController` se quedan en el contrato.
3. **Selección múltiple:** un estado de selección reutilizable (en `ui/common` o `ui/components`, con `SavedStateHandle` o `rememberSaveable` para sobrevivir a la rotación) y la barra contextual. Conectarlo en P2, detalle de álbum, detalle de artista y la sección Canciones de P7, con pulsación larga (`combinedClickable` + háptica `LongPress`), casilla con `Role.Checkbox` y ocultación del ⋮ y del FAB. Limpiar de la selección los ids que ya no están en la lista.
4. **P6 con varias canciones:** la hoja «Agregar a playlist» y el diálogo «Nueva playlist» aceptan una lista de ids; un solo `addSongs` en el orden visible; textos de CA-S.4 y CA-S.5 con `plurals`; con una sola canción, los textos de la v1 (CA-6.2, CA-6.3).

**Verificación**
- `.\gradlew.bat assembleDebug test lintDebug` en verde.
- Tests de ViewModel con fakes: entrar, marcar, desmarcar la última (sale), Seleccionar todo, limpiar ids que desaparecen, orden visible en `addSongs`, un solo `addSongs` por acción, y los tres textos de CA-S.4 (todas, algunas, ninguna) más CA-S.5.
- Test de la barra: durante el arrastre no hay `seekTo` y al soltar hay exactamente uno (ViewModel o Compose con Robolectric).
- Al menos 2 tests de Compose con Robolectric: pulsación larga muestra la barra contextual con "1 seleccionada"; en P9 no hay nodo con el texto o la descripción "Cola".
- Prueba del dueño (APK del PR): arrastrar el círculo; P9 sin Cola; seleccionar varias canciones en Canciones, en un álbum, en un artista y en Buscar, y agregarlas a una playlist existente (con alguna repetida) y a una nueva; rotar con la selección hecha.

### Release 1.1.0 — Claude Sonnet (el de A) · tras mergear A y B
1. Desde `main` actualizado, `.\gradlew.bat clean assembleDebug test lintDebug assembleRelease` en verde.
2. Copiar el APK a `C:\Users\USER\.tictune\TicTune-1.1.0.apk` (`docs/RELEASE.md`) y verificar con `apksigner verify --print-certs` que la huella es la de siempre.
3. Reportar al coordinador la ruta, la huella y la salida de `aapt dump badging` (`versionCode='2'`, `versionName='1.1.0'`). No hace falta PR si no cambia ningún archivo del repo.

El Auditor comprueba el APK (CA-Q.5) y el dueño lo instala **encima** de la 1.0.0, sin desinstalar: las playlists y los ajustes se conservan.
