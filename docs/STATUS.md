# Estado de TicTune

Lo actualiza el Auditor (Claude). Cada agente debe releerlo antes de trabajar.

| Fase / tarea | Dueño | Estado | Notas |
|---|---|---|---|
| Fase 0: preparación | Plancito | Hecha | repo, entorno, modelos, Figma MCP y skills verificados por los 4 agentes |
| Fase 1: SPEC + PLAN | Claude | Hecha | [PR #1](https://github.com/LuisibrosGD/tictune-mp3/pull/1), [PR #2](https://github.com/LuisibrosGD/tictune-mp3/pull/2) (sin coautores) |
| Fase 2: Figma | Command Code | En revisión del dueño | Auditoría aprobada en la ronda 2 (2026-11-26). Ids y notas para T5 abajo, en "Figma · ids para T1 y T5" |
| T1 Base | Qoder | Hecha | [PR #5](https://github.com/LuisibrosGD/tictune-mp3/pull/5), mergeado el 2026-11-26. Aprobado en la ronda 2: los 4 bloqueantes y los menores pedidos, resueltos. `core/model`, `core/contract` y `core/fake` quedan congelados. Desvíos y pendientes abajo, en "T1 · desvíos aceptados" y "T1 · pendientes para T5 y Fase 4" |
| T2 Player | Antigravity (arreglos de la ronda 2: Claude Sonnet) | Hecha | [PR #10](https://github.com/LuisibrosGD/tictune-mp3/pull/10) y [PR #12](https://github.com/LuisibrosGD/tictune-mp3/pull/12), mergeados el 2026-11-27. Aprobado en la ronda 2 (2026-11-27): el cierre de la app al quitar y mover con aleatorio (B1), la guía de prueba del dueño (B2), el código muerto (M1), los comandos vacíos de `onConnect` y el doble toque al acabar la cola, resueltos; 120 tests en total. Con el PR #12 en `main`, la Fase 3b queda lista para la prueba del dueño con la pantalla de depuración (pasos en el cuerpo del PR #12). Desvíos y pendientes abajo, en "T2 · desvíos aceptados" y "T2 · pendientes para T5"; la rama remota `feat/T2-player` sobra |
| T3 TimeAnnouncer | Command Code (arreglos de la ronda 1: Claude Sonnet) | Hecha | [PR #16](https://github.com/LuisibrosGD/tictune-mp3/pull/16), mergeado el 2026-11-27. Aprobada en la ronda 2 (2026-11-27). Resueltos los 3 bloqueantes: avisos del TTS procesados en el hilo principal y frase marcada antes de hablar (B1), vuelta a la voz por defecto (B2) y `stop()` sin uso (B3). También los 6 menores; 221 tests en total. Command Code se quedó sin créditos a mitad de los arreglos y Claude Sonnet los terminó. Desvíos y pendientes abajo, en "T3 · desvíos aceptados", "T3 · prueba del dueño" y "T3 · pendientes para Fase 4"; la rama remota `feat/T3-hora` sobra |
| T4 Biblioteca + playlists | Command Code | Hecha | [PR #9](https://github.com/LuisibrosGD/tictune-mp3/pull/9), mergeado el 2026-11-27. Aprobado en la ronda 2 (2026-11-27): los 3 bloqueantes (índices visibles en `moveSong`/`insertSong`, reconsulta antes del escaneo en `rescan`, disco y pista desde `TRACK`) y las 6 observaciones menores, resueltos; 77 tests. La prueba del dueño (CA-L.2, CA-L.3/CA-12.2) espera a T5 en `main`. Desvíos y pendientes abajo, en "T4 · desvíos aceptados" y "T4 · pendientes para T5" |
| T5 UI | Claude Sonnet | Hecha | [PR #15](https://github.com/LuisibrosGD/tictune-mp3/pull/15), mergeado el 2026-11-27. Aprobada en la ronda 2 (2026-11-27), tras el rebase sobre `main` con T3: los 7 puntos del rebase y las 5 observaciones de la ronda 1, resueltos; el reloj de P9 y P11 usan el `DefaultTimeAnnouncer` real; 342 tests en total (121 de `ui`). Con el PR #15 en `main`, la **Fase 3c está lista para la prueba del dueño** con el icono TicTune (guía en el cuerpo del PR #15). Desvíos, prueba y pendientes abajo, en "T5 · desvíos aceptados", "T5 · prueba del dueño" y "T5 · pendientes para Fase 4". Pasó de Antigravity (sin cuota unos 7 días) a Claude Sonnet 5.5 (`claude-sonnet-5-5`, esfuerzo medio) el 2026-11-27 |
| Fase 4: auditoría final + APK | Claude / Claude Sonnet | Auditoría final **APROBADA** (ronda 2); [PR #23](https://github.com/LuisibrosGD/tictune-mp3/pull/23) listo para merge | En `main` (`705fa44`): arreglo de la voz ([PR #20](https://github.com/LuisibrosGD/tictune-mp3/pull/20)) y firma del release con R8 ([PR #19](https://github.com/LuisibrosGD/tictune-mp3/pull/19), aprobado en la ronda 1; lo hizo Claude Sonnet en vez de Command Code). Auditoría final: CAMBIOS en la ronda 1 (zona horaria, pantallas de depuración, test inestable), resueltos en el PR #23 de Claude Sonnet y aprobados en la ronda 2 (2026-11-27); ver "Fase 4 · auditoría final". Falta: (1) mergear el PR #23 y después este PR de docs; (2) regenerar `C:\Users\USER\.tictune\TicTune-1.0.0.apk` desde `main` y verificar la huella; (3) **prueba final del dueño** con `docs/PRUEBA-FINAL.md` |

| v1.1: docs | Claude Opus | Hecha | [PR #24](https://github.com/LuisibrosGD/tictune-mp3/pull/24), mergeado: SPEC v1.1, PLAN §5, este estado y `docs/AGENTS-SKILLS.md` |
| v1.1 A: intervalo desde 1 min + versión 1.1.0 | Claude Sonnet | Hecha | [PR #25](https://github.com/LuisibrosGD/tictune-mp3/pull/25), mergeado el 2026-11-28. Aprobada en la ronda 1. CA-11.5, CA-11.6, CA-Q.5. Ver «v1.1 · auditoría» abajo |
| v1.1 B: círculo en la barra, sin Cola, selección múltiple | Claude Sonnet | Hecha | [PR #26](https://github.com/LuisibrosGD/tictune-mp3/pull/26), mergeado el 2026-11-28. Aprobada en la ronda 1. CA-9.1, CA-9.7, CA-9.8, CA-6.1, CA-S.1 a CA-S.7. Ver «v1.1 · auditoría» abajo |
| v1.1 release 1.1.0 | Claude Sonnet / Claude Opus | Hecha | `C:\Users\USER\.tictune\TicTune-1.1.0.apk` (2026-11-28 00:32, tras el merge de A y B): `versionCode='2' versionName='1.1.0'` y la huella de `docs/RELEASE.md` (comprobado el 2026-11-28). En su prueba, el dueño reportó carátulas repetidas: lo arregla la v1.1.1 |
| v1.1.1: carátula por canción | Claude Sonnet | **APROBADA** (ronda 1), lista para merge | [PR #28](https://github.com/LuisibrosGD/tictune-mp3/pull/28) (`fix/caratula-por-cancion` @ `b7af690`). `Song.artworkUri` pasa a `audio/media/{id}/albumart`; versión 1.1.1 (`versionCode 3`). CA-2.1, CA-13.1, CA-Q.5. Ver «v1.1.1 · auditoría» abajo. Falta: mergear el PR #28 y después este PR de docs, generar `C:\Users\USER\.tictune\TicTune-1.1.1.apk` desde `main` con la huella de siempre, y la prueba del dueño con la lista del PR #28 |

Figma: https://www.figma.com/design/KnW6xrlkxDpx70dK54zwra (file key `KnW6xrlkxDpx70dK54zwra`)

## Equipo

Desde el 2026-11-27, para la v1.1 (modelos y skills en `docs/AGENTS-SKILLS.md`):

| Agente | Tareas |
|---|---|
| Claude Opus 5.5 (`claude-opus-5-5`, esfuerzo medio) | Auditor: SPEC, PLAN, auditorías y `docs/STATUS.md` |
| Claude Sonnet 5.5 (`claude-sonnet-5-5`, esfuerzo medio) | Todo el código: v1.1 A y B, el APK 1.1.0 y la v1.1.1 |
| El dueño | Prueba la app en su teléfono con el APK de cada PR y dice qué falta (PLAN §1 regla 9, §3.3) |

En la v1, Qoder hizo T1; Antigravity, T2; Command Code, el Figma, T4 y T3. Los tres salen del equipo.

## Figma · ids para T1 y T5

Auditado el 2026-11-26, ronda 2. Todo frame mide 360 × 800 y se llama `NN Nombre / Estado / Tema`.

**T1 (tema)**
- Colección de variables `TicTune / Color` (`VariableCollectionId:20:2`): 31 roles M3 con los valores de Cobre, en los modos `Claro` (`20:0`) y `Oscuro` (`20:1`).
- Página **Paletas** (`0:1`), frame `12:2`: hex de los 31 roles en claro y oscuro para Cobre (`13:2`), Menta (`16:2`) e Índigo (`16:344`). De aquí salen los 6 `ColorScheme` de `colorSchemeFor()`.
- Texto: Roboto con los 13 estilos de la escala M3.
- Icono de la app: `24:100` (fondo) y `24:101` (primer plano).

**T5 (UI)**
- **Componentes** (`21:2`):

  | Componente | Id |
  |---|---|
  | Barra superior | `22:2` |
  | NavigationBar | `22:10` |
  | Fila de canción, Normal y Sonando | `23:2`, `23:13` |
  | Tarjeta de álbum | `23:24` |
  | Mini-player | `23:30` |
  | Chip del reloj: Activado sonando, Activado en pausa, Apagado, Falta la voz | `23:47`, `23:51`, `23:55`, `23:59` |
  | Fila de artista | `24:2` |
  | Fila de playlist | `24:9` |
  | Controles del reproductor | `24:16` |
  | Bottom sheet · Agregar a playlist | `24:38` |
  | Diálogo · Nueva playlist | `24:68` |
  | Estado vacío · Biblioteca | `24:78` |
  | Estado vacío · Búsqueda sin resultados | `24:86` |
  | Estado · Sin voz en español | `24:92` |
  | Menú por canción | `55:2` |
  | Diálogo · Eliminar playlist | `55:31` |
  | Hoja · Intervalo (P11) | `58:2` |
  | Aleatorio {Apagado, Activado} | `66:73` |
  | Repetir {Apagado, Todo, Una} | `66:83` |

- **Pantallas** (Claro en `21:3`, Oscuro en `21:4`):

  | Pantalla | Claro | Oscuro |
  |---|---|---|
  | P1 Permisos · Primer arranque | `26:2` | `36:162` |
  | P1 Permisos · Denegado | `26:13` | `36:173` |
  | P2 Canciones · Normal | `29:2` | `36:185` |
  | P2 Canciones · Biblioteca vacía | `29:135` | `36:318` |
  | P2 Canciones · Cargando | `30:2` | `36:378` |
  | P3 Álbumes | `30:37` | `36:413` |
  | P3 Detalle de álbum | `30:120` | `36:496` |
  | P4 Artistas | `30:208` | `36:584` |
  | P4 Detalle de artista | `30:287` | `36:663` |
  | P5 Playlists · Normal | `32:2` | `36:743` |
  | P5 Playlists · Vacío | `32:85` | `36:826` |
  | P5 Detalle de playlist · Normal | `32:127` | `36:868` |
  | P5 Detalle de playlist · Edición | `53:2` | `53:146` |
  | P6 Agregar a playlist | `33:2` | `36:964` |
  | P7 Buscar · Resultados | `33:72` | `36:1034` |
  | P7 Buscar · Sin resultados | `33:136` | `36:1098` |
  | P8 Mini-player | `33:156` | `36:1118` |
  | P9 Reproductor | `35:2` | `36:1251` |
  | P10 Cola | `35:51` | `36:1300` |
  | P11 Decir la hora | `36:2` | `36:1373` |
  | P12 Ajustes | `36:59` | `36:1430` |
  | P12 Carpetas excluidas | `66:84` | `66:140` |
  | P13 Notificación | `36:137` | `36:1508` |

- **Estados** (`21:5`), solo en claro:

  | Estado | Id |
  |---|---|
  | Biblioteca vacía | `36:1533` |
  | Cargando | `36:1593` |
  | Permiso denegado | `36:1628` |
  | Búsqueda sin resultados | `36:1640` |
  | Playlist vacía | `36:1660` |
  | Sin voz en español | `36:1702` |

**Notas para T5.** No bloquean la aprobación, pero el código debe hacer lo correcto en estos casos:
1. **Iconos de Repetir:** en `66:83`, Apagado y Todo usan por error el icono "repetir una" (con el 1). En código van `Icons.Rounded.Repeat` para Apagado y Todo y `Icons.Rounded.RepeatOne` para Una. Apagado se tiñe con `onSurfaceVariant`; Todo y Una van sobre `secondaryContainer`.
2. **Contorno negro en iconos:** los iconos añadidos en la ronda 2 tienen un trazo negro de 1 px que no sale de ninguna variable. Afecta a:
   - los componentes Aleatorio, Repetir, Menú por canción y Controles del reproductor;
   - P5 Normal y Edición, P10, P11, P12 Carpetas excluidas y P13.

   Usa Material Symbols Rounded sin contorno, teñidos con el `colorScheme`.
3. **P5 Edición en oscuro** (`53:146`): no copies esa versión.
   - Tiene dos columnas de asas, un lápiz junto a **Listo** y la fila que se desliza en color `error`.
   - La referencia es `53:2`: una sola columna de asas, solo **Listo** y la fila que se desliza en `primaryContainer`.
4. **Mini-player:** `30:37`, `30:120` y `30:287` lo dibujan sin pausa ni siguiente, y sus copias en oscuro igual. Usa un único composable según el componente `23:30`, que sí los tiene.
5. **Hoja Intervalo** (`58:2`): el selector de minutos (5–180, pasos de 5) solo se activa con **Personalizado**.
6. **P13:** la notificación la dibuja el sistema con Media3 (`DefaultMediaNotificationProvider`). El frame solo sirve de referencia de contenido; no se programa a mano.
7. **Instancias:** casi ninguna pantalla usa instancias de los componentes. En código, cada componente es un único composable reutilizado en todas las pantallas.
8. **Paletas:** solo el selector Paleta de P12 dibuja Menta e Índigo, con muestras fijas que no cambian con la paleta activa. Durante la auditoría se quitaron del Figma la página "Paletas en uso" y los modos Menta/Índigo de las variables, como pide PLAN §4 Paso B. Para Menta e Índigo vale la página Paletas.

## T1 · desvíos aceptados

Aceptados por el Auditor en la ronda 1 del PR #5. Nadie sube estas versiones por los avisos de lint (`GradleDependency`, `NewerVersionAvailable`) sin pasar por el Auditor.

- **`android.disallowKotlinSourceSets=false`** (`gradle.properties`): provisional.
  - Por qué: AGP 9.5 con Kotlin integrado rechaza las fuentes que KSP registra por `KotlinSourceSet`.
  - Cuándo se revisa: en la Fase 4 o al subir AGP o KSP.
  - Salida limpia: una versión de KSP que use `AndroidSourceSet.kotlin`.
- **Compose BOM `2026.09.00`**: la `2026.11.01` exige compileSdk 37.1, y SPEC §2 fija la plataforma `android-37.0`.
- **Coil `3.4.0`**: 3.5+ arrastra `kotlin-stdlib 2.4`, que el compilador Kotlin 2.2 de AGP 9.5 no lee. Por lo mismo, coroutines `1.10.2` y serialization `1.9.0` no están en la última versión.
- **Permiso transitivo `ACCESS_NETWORK_STATE`**: lo añade Media3 (`media3-exoplayer`/`media3-common`) al manifiesto fusionado. No es `INTERNET`; ExoPlayer solo lo usa para saber el tipo de red.

No son desvíos:
- El test de DataStore con Robolectric: lo permite PLAN T1 paso 5.
- Los hex de Menta e Índigo: coinciden los 186 valores con la página Paletas.

## T1 · pendientes para T5 y Fase 4

No bloquearon el merge del PR #5. Las rutas son de `app/src/main/`. Los de T5 quedan resueltos en el PR #15.

**T5**
1. **Doble reescaneo** (`PermissionsRoute`): al conceder el permiso, `rescan()` corre en el callback y otra vez en `ON_RESUME`. Debe correr una sola vez.
2. **Estado denegado de P1** (frame `26:13`):
   - "Intentar de nuevo" solo aparece si `shouldShowRequestPermissionRationale` lo permite;
   - el botón Permitir no se muestra.
3. **CA-1.6:** `startDestination` se calcula una vez y `NavController` restaura la pila. Hay que comprobar el permiso en `ON_RESUME` desde el shell.
4. **Arranque sin destellos** (`MainActivity`, `res/values*/themes.xml`):
   - mientras DataStore no emite, se pintan Cobre y el modo Sistema, también en las barras;
   - `windowBackground` es blanco o negro en vez de `surface` de Cobre (`#FFF8F4` y `#1A120C`);
   - el primer `enableEdgeToEdge` llega después de la primera composición, así que conviene llamarlo también antes de `setContent`.

   `MainActivity` y `themes.xml` son de T1: si T5 los toca, debe declararlo en su PR.
5. **Roles fuera del Figma:** `surfaceDim`, `surfaceBright` y los `*Fixed` quedan con los valores de base de M3. No usarlos, o derivarlos de la paleta.

**Fase 4**
- Revisar `android.disallowKotlinSourceSets=false` (ver "T1 · desvíos aceptados").

## T2 · desvíos aceptados

Aceptados por el Auditor en los PR #10 y #12.

- **CA-R.8 con Toast en vez de Snackbar:** el contrato congelado (`PlayerController`/`PlaybackState`) no tiene canal de errores para la UI. CA-R.8 admite "aviso". El Toast nuevo reemplaza al anterior. Si en la v2 el contrato gana un canal de eventos, T5 lo pasa a Snackbar.
- **`app/src/debug/AndroidManifest.xml`:** declara `PlayerDebugActivity` (segundo icono, "TicTune Player (debug)"). No toca el manifiesto principal y no entra al release.
- **Tests de la pantalla de depuración en `app/src/testDebug/`:** `src/debug` no existe en release.
- **CA-R.7:** solo `stop()` tiene test. `start()` se revisó en el código; se podrá ver cuando llegue T3.
- **Posición cada 250 ms:** cumple "al menos cada 500 ms" de SPEC §3.4.

## T2 · pendientes para T5

No bloquearon la aprobación. El 1 y el 2 quedan resueltos en el PR #15; el 4 y el 5 van en la prueba del dueño de la Fase 3c.

1. **`open_player` (CA-13.3):** `MainActivity` aún no lee el extra. La intención de la notificación usa `SINGLE_TOP|CLEAR_TOP`, así que hay que leerlo en `onCreate` y en `onNewIntent` y abrir el Reproductor. `MainActivity` es de T1: si T5 lo toca, lo declara en su PR.
2. **`playSongs(shuffle = false)` apaga el aleatorio.** Es coherente con CA-2.3 (la cola queda en el orden visible), pero el botón Aleatorio de P9 se ve apagado después de tocar una canción.
3. ✅ **La pantalla de depuración se quedó** en `app/src/debug` hasta la Fase 4; se quitó en el PR #23.
4. **Prueba del dueño, CA-R.4 (O5):** el `PlayerController` singleton mantiene el servicio enlazado mientras vive el proceso. Si al pausar y quitar la app la notificación no desaparece, se corrige en una rama `fix/T2-…`.
5. **Conexión fallida (resto de O4):** si `buildAsync` falla, las órdenes en cola esperan a la siguiente orden. Solo se arregla si la prueba del dueño lo muestra.

## T4 · desvíos aceptados

Aceptados por el Auditor en el PR #9.

- **Rama `feat/T4-biblioteca`** en vez de `feat/T4-library-playlists`: la pidió el coordinador.
- **Sin `res/values/strings_library.xml`:** T4 no tiene textos de UI. Los nombres de respaldo ("Artista desconocido", "Álbum desconocido", "Sin título") son datos del modelo, como fija SPEC §3.3.
- **`getSongsByIds` también filtra las carpetas excluidas** (CA-L.3, "todos los métodos"). Por eso `observePlaylistSongs` oculta esas canciones en el detalle de playlist (CA-12.2).
- **Interfaces internas:** `LibraryDataSource` y `LibraryTrack` (con `year` y `discNumber`) son del paquete `library/` y no forman parte de los contratos.

## T4 · pendientes para T5

No bloquearon la aprobación del PR #9. El 1, el 2, el 3 y el 5 quedan resueltos en el PR #15; el 6 va en la prueba del dueño de la Fase 3c.

1. **Índices de playlist:** `moveSong(fromIndex, toIndex)` e `insertSong(index)` usan posiciones de la lista que emite `observePlaylistSongs`, que es la que se ve. T4 las traduce a las entradas guardadas, incluidas las ocultas.
   - Cada llamada consulta MediaStore, así que `moveSong` va una sola vez al soltar la fila, no en cada paso del arrastre.
   - Deshacer llama a `insertSong` con el índice visible que tenía la canción.
2. **`Playlist.songCount`** cuenta las entradas guardadas, también las de canciones borradas o de carpetas excluidas. En el detalle de playlist (P5), el número de canciones sale del tamaño de la lista visible; en la lista de playlists, "N canciones" puede ser mayor.
3. **Carpetas excluidas:** la exclusión compara la carpeta exacta (`Music/Rock/`), así que excluir `Music/` no oculta `Music/Rock/`. P12 muestra una casilla por cada carpeta de `observeFolders()`, como pide la SPEC.
4. **Artista del álbum:** `Album.artist` es el de la primera canción del álbum. En recopilatorios puede no ser el artista del álbum. No lo pide la SPEC.
5. **Primera emisión:** los Flow de la biblioteca llegan unos 300 ms después de suscribirse (debounce del `ContentObserver`). Al volver a una pantalla puede verse un instante la lista anterior. El estado "Cargando" de P2 depende de la primera emisión y de `scanState`, como dice la SPEC.
6. **Prueba del dueño con T5 en `main`:**
   - CA-L.2: añadir o borrar un audio y ver que la lista cambia sin reiniciar.
   - CA-L.3 / CA-12.2: excluir una carpeta y ver que sus canciones desaparecen de Canciones, Álbumes, Artistas, Buscar y del detalle de playlist; al volver a incluirla, reaparecen.

   Lo que falle se corrige en una rama `fix/T4-…`.

## T3 · desvíos aceptados

Aceptados por el Auditor en el PR #16.

- **Pantalla de depuración en `app/src/debug`:** declara `AnnouncerDebugActivity` (otro icono, "TicTune Decir la hora (debug)") en `app/src/debug/AndroidManifest.xml`. Sus tests están en `app/src/testDebug/`. Se queda hasta la Fase 4, como la de T2.
- **`strings_timeannouncer.xml` en `app/src/debug/res/values/`** en vez de `res/values/` (PLAN T3): solo lo usa la pantalla de depuración, así que no entra al release.
- **Interfaces internas del paquete:** `TtsEngine`, `TtsEngineFactory`, `SpeechFocusGateway` y `AnnouncerSpeaker` no son contratos. Sirven para probar sin el `TextToSpeech` de Robolectric, que nunca llama a `onInit`.
- **CA-T.10 con test simulado:** la llamada real la prueba el dueño (ver "T3 · prueba del dueño").
- **Regla 3 de SPEC §5.1 ("detener reinicia la cuenta") solo en `stop()`:** el contrato congelado solo da `isPlaying`. Si la cola termina y el servicio sigue vivo, la cuenta queda congelada, como en una pausa. No afecta a CA-T.4.
- **El TTS vive en el hilo principal** con el scope del servicio, como exige `TextToSpeech`. Los avisos del motor llegan en otro hilo y pasan al principal.
- **La frase se corta ante cualquier pérdida de foco (`LOSS`, `LOSS_TRANSIENT`)**, también si la pide el propio reproductor. Pasa al dar a reproducir durante **Probar** cuando el reproductor no tenía el foco (sin música desde que se abrió la app, o tras detenerse). Pausar no suelta el foco y, con la música sonando, el reproductor solo atenúa, así que un anuncio normal no se corta.
- **En modo no alineado, un parpadeo de `isPlaying` al saltar o buscar** retrasa el próximo anuncio esos mismos milisegundos: se cuentan minutos de música (regla 3).
- **"Voz por defecto" solo se comprueba en el teléfono**, desde P11 (T5): la pantalla de depuración no tiene selector de voz. Los tests comprueban que se vuelve a llamar a `setLanguage`, que es lo que restablece la voz por defecto del idioma.
- **Rama `feat/T3-hora`** en vez de `feat/T3-time-announcer`.

## T3 · prueba del dueño

Con el APK debug del PR #16 y el icono "TicTune Decir la hora (debug)". Pasos completos en el cuerpo del PR.

- **CA-T.8:** con intervalo de 1 min, la música baja mientras habla, vuelve a su nivel en menos de medio segundo y no se pausa.
- **CA-T.9:** con la pantalla bloqueada sigue anunciando.
- **CA-T.10:** una llamada real pausa la música y los anuncios; al colgar, vuelve solo si sonaba antes. Si la llamada entra mientras habla, la frase se corta y no suena encima del tono.

Lo que falle se corrige en una rama `fix/T3-…`.

## T3 · pendientes para Fase 4

No bloquearon la aprobación del PR #16. Los 7 puntos para el rebase de T5 quedan resueltos en el PR #15.

**Fase 4**
- ✅ **Resuelto en el PR #23. Zona horaria:** `Clock.systemDefaultZone()` (T1, `core/di`) fija la zona al crear el singleton. Un cambio de hora se nota; un cambio de zona no (regla 6). Calcular con `ZoneId.systemDefault()` en cada cálculo o usar un `Clock` que siga la zona del sistema.
- **Voces sin descargar:** las voces se filtran por `locale.language == "es"` sin mirar `Voice.getFeatures()` (`notInstalled`), así que pueden salir voces no descargadas. No lo pide la SPEC.
- **`TtsEngine`, `TtsEngineFactory` y `SpeechFocusGateway` son `public`:** podrían ser `internal`.
- ✅ **Resuelto en el PR #23** (se fue con la pantalla). **Lint:** `InlinedApi` de `POST_NOTIFICATIONS` en `AnnouncerDebugActivity`, ya protegido por la comprobación de versión. Se va con la pantalla de depuración.

## T5 · desvíos aceptados

Aceptados por el Auditor en el PR #15 (rondas 1 y 2).

- **`MainActivity.kt` y `values{,-night}/themes.xml` (de T1):** los pedían T1-4 y T2-1. Usa la constante `PlaybackEngine.EXTRA_OPEN_PLAYER`.
- **`FakeTimeAnnouncer` pasa de `core/fake` (congelado) a `app/src/test/`** sin cambiar su contenido, para que no entre en la app; lo pidió el coordinador. Solo lo usan tests. Los demás fakes siguen en `core/fake` porque los usan las previews.
- **Aprobados por el coordinador antes de programar:** sin ⋮ en la barra del detalle de álbum (`30:120`) ni de la Cola (`35:51`); ⋮ por fila en la Cola y en el detalle de artista (CA-6.1 manda sobre el Figma); Carpetas excluidas sin "N archivos de audio".
- **Ruta `ExcludedFolders`**, **"Aleatorio todo" oculto sin canciones**, **"Ver todo" en la misma pantalla** y **`ERROR` del TTS tratado como falta de voz** (chip, tarjeta "Instalar voz" y Probar deshabilitado): pasan a SPEC §4.1, CA-2.4, P7 y P11.
- **Cuadrícula de álbumes con 8 dp** entre columnas (Figma 16): con 16 dp, `Adaptive(160.dp)` da una sola columna en 360 dp.
- **P11:** la lista de voces empieza por "Voz predeterminada" (`voiceName = null`); la línea de estado va antes de la nota, como en `36:2`.
- **Casos que la SPEC no define:** artista borrado vuelve atrás con Snackbar; "Actualizada hoy / ayer / el …" en el detalle de playlist (Figma); mini-player en Buscar (regla de §4.1).
- **Tests de Compose en `app/src/testDebug/`**, como T2.
- **"Apagado" sale de los ajustes** (`settings.announcer.enabled`) y no de `status.enabled`, que vale `false` mientras el servicio no arranca y tras `stop()`.
- **"En pausa" llega 500 ms tarde** al pausar de verdad, a cambio de que el reloj no parpadee al saltar o buscar (P9 y P11).

## T5 · prueba del dueño

Con el APK debug del PR #15 (o de `main` tras el merge) y el icono **TicTune**. La guía completa, pantalla por pantalla y con los 12 pasos de "Decir la hora", está en el cuerpo del PR #15. Sirve también para las pruebas pendientes de T2 (CA-R.x, CA-13.x, CA-R.4), T3 (CA-T.8 a T.10) y T4 (CA-L.2, CA-L.3/CA-12.2).

- Lo que falle de la UI se corrige en una rama `fix/T5-…`; de la reproducción, `fix/T2-…`; de la voz, `fix/T3-…`; de la biblioteca, `fix/T4-…`.
- Si el dueño nota letras perdidas al escribir en Buscar o un arrastre que se suelta solo en la Cola cuando cambia la canción, avisa: los tests no lo pueden ver.

## T5 · pendientes para Fase 4

No bloquearon la aprobación del PR #15.

1. ✅ **Resuelto en el [PR #20](https://github.com/LuisibrosGD/tictune-mp3/pull/20)** (ver "Fase 4 · voz al volver a la app"). Era: **la falta de voz solo se comprueba al arrancar el motor** (`TtsSpeaker.initialize`, paquete de T3). Tras "Instalar voz", la tarjeta sigue hasta que el servicio se vuelve a crear, y como el `PlayerController` mantiene el servicio enlazado mientras vive el proceso, hace falta **forzar la detención** de la app (la guía del dueño lo pide en los pasos 11 y 12). Cumple SPEC §5.2 ("si al iniciar no hay voz en español…"), así que no bloquea. Se arregla en una rama `fix/T3-…` antes del release, sin tocar contratos: por ejemplo, que `timeannouncer/` vuelva a comprobar el idioma cuando la app vuelve al frente mientras el estado sea `NO_SPANISH_VOICE`. La asigna el coordinador (T3 es de Command Code; si sigue sin créditos, Claude Sonnet). El Auditor la revisa en la auditoría final.
2. **Ramas remotas** `feat/T2-player`, `feat/T3-hora` y `feat/T5-ui` (tras el merge): sobran.

## Fase 4 · voz al volver a la app (PR #20)

[PR #20](https://github.com/LuisibrosGD/tictune-mp3/pull/20), rama `fix/T3-voz`, aprobado por el Auditor en la ronda 1 (2026-11-27) y mergeado el mismo día. Resuelve el pendiente 1 de "T5 · pendientes para Fase 4". 353 tests (342 + 11), lint con los mismos 11 avisos.

- **Recomprobación:** mientras `ttsState` sea `NO_SPANISH_VOICE` o `ERROR`, cada vez que una pantalla de TicTune vuelve al frente, `TtsSpeaker.recheckVoice()` apaga el motor (`shutdown()`) y crea otro. El estado no cambia hasta que el motor nuevo avisa (sin parpadeo en el chip ni en P11), y un motor descartado que avisa tarde se ignora. Con `READY` o `INITIALIZING` no hace nada, así que no toca una frase en curso ni el ducking (solo se habla en `READY`). `stop()` cancela la escucha. Pasa a SPEC §5.2.
- **`<queries>` con `android.intent.action.TTS_SERVICE`** en el manifiesto: la documentación de `TextToSpeech` lo pide con `targetSdk` ≥ 30. `TtsManifestTest` lo comprueba sobre el manifiesto fusionado.

**Desvíos aceptados**
- **`Application.ActivityLifecycleCallbacks.onActivityResumed`** (costura `AppForegroundSource`) en vez de `ProcessLifecycleOwner` `ON_START`: no añade dependencias y también avisa cuando lo que tapaba la app era un diálogo. Coste: una recomprobación de más al rotar o tras un diálogo, solo mientras falta la voz.
- **Fuera de `timeannouncer/`:** el bloque `<queries>` de `AndroidManifest.xml` (aprobado por el coordinador) y 2 líneas en `ui/announcer/RealTimeAnnouncerTest.kt` por el parámetro nuevo del constructor.
- **`AppForegroundSource` es `public`**, como las otras costuras de T3 (ver "T3 · pendientes para Fase 4").

**Prueba del dueño** (filas 11 y 12 de "Decir la hora" en el cuerpo del PR #15, ya actualizadas; necesitan un APK con el PR #20)
- Fila 11: para provocar la falta de voz hay que seguir forzando la detención, porque con la voz ya lista no se vuelve a comprobar. Es un paso de preparación, no lo que vive un usuario.
- Fila 12: tras instalar la voz y volver **sin forzar la detención**, la tarjeta desaparece y **Probar** habla.
- **Probar** aunque nunca haya salido "falta la voz": el fallo que tapa `<queries>` no se ha visto en un teléfono.

**Limitaciones conocidas** (no bloquean; la SPEC solo pide la comprobación al iniciar)
- Si la descarga de la voz termina con TicTune ya en primer plano, no se nota hasta la siguiente vuelta al frente (la fila 12 lo dice).
- Si se borra la voz con el estado en `READY`, no se detecta hasta que el servicio se vuelve a crear: los anuncios fallan en silencio (el foco se abandona en `onError`) y el chip no avisa.

## v1.1.1 · auditoría

2026-11-28, ronda 1 del [PR #28](https://github.com/LuisibrosGD/tictune-mp3/pull/28) (`b7af690`): **APROBADO**.

- **Causa:** `Song.artworkUri` usaba `audio/albumart/{albumId}`. MediaStore genera una sola imagen por `albumId`, sacada de un solo archivo, y junta en un `albumId` canciones de discos distintos (sin etiqueta de álbum, el álbum es la carpeta). En la notificación, esa URI además pisaba la imagen embebida que lee ExoPlayer. VLC lee la imagen de cada archivo; por eso allí se veían bien.
- **Cambio:** `Song.artworkUri` = `audio/media/{id}/albumart` (`library/MediaStoreMapper.kt`). `Album.artworkUri` sigue en `audio/albumart/{albumId}`, ahora construida en `MediaStoreLibraryRepository`. Player y UI no cambian. SPEC §3.3 y §3.5 actualizados.
- **Test de reproducción:** con los tests del PR y el código de `main` fallan 5 tests de `library`, entre ellos `dos canciones del mismo albumId no comparten la URI de la caratula`. Con el PR pasan.
- **Build:** `./gradlew clean test assembleRelease lintDebug` en verde: 395 tests, 0 fallos; lint con 0 errores y los 9 avisos de siempre. CI en verde.
- **Release:** `aapt` da `versionCode='3' versionName='1.1.1'`, sin `debuggable`; la huella SHA-256 es la de `docs/RELEASE.md`. Se instala encima de la 1.1.0.
- **Coil y Media3:** las dos abren la URI nueva igual que la vieja (`ContentResolver.openAssetFileDescriptor` u `openTypedAssetFileDescriptor`). MediaProvider de Android 10+ resuelve la ruta por canción con la miniatura de ese archivo. No probado en dispositivo.
- **Desvíos aceptados:**
  - `core/model/Models.kt` (congelado): solo el comentario de `Song.artworkUri`, igual que en SPEC §3.3. Ninguna firma cambia.
  - `app/build.gradle.kts`: solo `versionCode` y `versionName`.
- **Límites** (SPEC §3.5): en Android 9 o anterior el bug sigue (el dueño tiene Android 15); una canción sin imagen embebida muestra el jpg/png de su carpeta o el marcador; la tarjeta de un álbum que junta canciones distintas muestra una sola imagen.
- **Observaciones no bloqueantes:**
  - `core/fake/FakeLibraryRepository.kt` (congelado) sigue con la URI de álbum en sus canciones de ejemplo. Solo afecta a previews y tests con el fake.
  - En la prueba del dueño, mirar la fluidez al desplazar la lista: ahora se pide una miniatura por canción (CA-2.6).

## v1.1 · auditoría

2026-11-28, ronda 1 de las dos tareas. Las dos quedan **APROBADAS**.

**A · [PR #25](https://github.com/LuisibrosGD/tictune-mp3/pull/25)** (`c3f7b34`)
- **Build:** `./gradlew assembleDebug test lintDebug assembleRelease` en verde: 361 tests, 0 fallos; lint con 0 errores y los 9 avisos de siempre. CI en verde.
- **Release:** `aapt` da `versionCode='2' versionName='1.1.0'`; la huella SHA-256 es la de `docs/RELEASE.md`.
- **CA-11.5:** serie 1..9 y luego 10..180 de 5 en 5, con vecinos y topes. Los tests recorren la serie entera en los dos sentidos.
- **CA-11.6:** `coerceIn(1, 180)` al guardar y al leer, sin `BuildConfig`.
- **CA-Q.5:** Acerca de lee `BuildConfig.VERSION_NAME`.
- **Desvíos aceptados:**
  - Tests nuevos en `timeannouncer/` para 1 min (alineado, no alineado, pausa y solape), sin tocar producción.
  - Una línea de `testDebug/.../ui/ContentScreensTest.kt` (de B) para quitar `allowOneMinute`.

**B · [PR #26](https://github.com/LuisibrosGD/tictune-mp3/pull/26)** (`bb2902c`)
- **Build:** `./gradlew assembleDebug test lintDebug assembleRelease` en verde: 381 tests, 0 fallos; lint con 0 errores y 9 avisos. CI en verde.
- **Contratos:** `core/**` no cambia; `addSongs(playlistId, songIds)` ya admitía un lote. Todo lo cambiado está en `ui/**`, `strings.xml` y tests de `ui`.
- **CA-9.1 y CA-9.7:** círculo siempre visible y 48 dp de alto táctil. La barra se deshabilita con duración 0 y el lector de pantalla dice «0:50 de 3:20». `seekTo` se llama una vez al soltar o al tocar la pista. Lo prueba `PlayerSeekBarTest`.
- **CA-9.8:** fuera la ruta `Queue`, `ui/queue/**`, su test y los textos. No queda ninguna referencia. Los tests de arrastre pasan al detalle de playlist. Un test comprueba que P9 no tiene «Cola».
- **CA-S.1 a CA-S.7:** la selección vive en el `SavedStateHandle` de `SongMenuViewModel`. Hay tests de ViewModel y de Compose con Robolectric en las cuatro pantallas, más uno de rotación con la actividad recreada y uno de la háptica.
  - Al salir de la pantalla la selección se descarta; al rotar, no.
  - Las canciones que desaparecen de la lista salen de la selección.
  - Se agrega con un solo `addSongs` y en el orden visible.
  - El detalle de playlist y P9 no cambian.
- **Interpretación aceptada (CA-S.4):** si se agrega **una** sola canción desde el modo selección, el aviso es el de la v1 («Agregada a «X»» / «Ya estaba en «X»»), como dice PLAN §5 B paso 4. «Se agregaron N…» sale con dos o más.
- **Decisión de diseño aceptada:** en el modo selección no se resalta la canción que suena; se resaltan las marcadas.

**Compatibilidad A + B:** el merge local de las dos ramas entra sin conflictos y la línea de `ContentScreensTest.kt` de A se conserva. `./gradlew assembleDebug test lintDebug assembleRelease` en verde con 393 tests (361 + 32), 0 fallos y lint con 9 avisos. Se pueden mergear en cualquier orden; la segunda debería rebasar y pasar el CI.

**Observaciones no bloqueantes**
- En los topes 1 y 180, − y + siguen habilitados aunque no hacen nada (A).
- `test` solo corre la variante debug; sigue en la lista de la v2 añadir `assembleRelease` al CI.

## Fase 4 · auditoría final

Sobre `main` `705fa44` (T1–T5, PR #20, PR #21 y PR #19), 2026-11-27. Ronda 1: **CAMBIOS** (3). Ronda 2, sobre el [PR #23](https://github.com/LuisibrosGD/tictune-mp3/pull/23) (`fix/auditoria-final` @ `e6ba571`): **APROBADO**.

- **Build:** `./gradlew clean assembleDebug test lintDebug assembleRelease` en verde en la 2.ª ejecución: 353 tests, 0 fallos; lint 0 errores y 11 avisos (los de siempre). En la 1.ª falló un test por tiempo (cambio 3). CI de `main` en verde.
- **Criterios:** los 104 CA tienen código y test, o un paso en `docs/PRUEBA-FINAL.md` (tabla CA → test en el informe de la auditoría). Contratos intactos desde T1, salvo el traslado aceptado de `FakeTimeAnnouncer`. Sin secretos en el repo ni en el historial. Sin coautores, salvo los 3 commits iniciales ya conocidos.
- **APK release:** el de `C:\Users\USER\.tictune\TicTune-1.0.0.apk` (2026-11-27 22:37) verifica con v2, RSA 4096 y la huella de `docs/RELEASE.md`; es `app.tictune` 1.0.0, sin `debuggable` y con el mismo contenido que `assembleRelease` de `705fa44`.

**Cambios requeridos en la ronda 1** (todos resueltos en el PR #23)
1. **Zona horaria** (`core/di/CoreModule.kt:38`): `Clock.systemDefaultZone()` fija la zona al crear el singleton. Tras un cambio de zona con el proceso vivo, los anuncios se alinean y se dicen en la zona vieja. Incumple SPEC §5.1 regla 6. Debe quedar un `Clock` que lea `ZoneId.systemDefault()` en cada `getZone()`, con test que cambie `TimeZone.setDefault`.
2. **Quitar las pantallas de depuración** de T2 y T3: `app/src/debug/**` y sus tests de `app/src/testDebug/…/player/debug` y `…/timeannouncer/debug`. Lint baja a 9 avisos y el APK release no cambia.
3. **Test inestable** (`player/PlaybackEngineExoPlayerTest.kt:228`): el límite de 5 s de reloj real de `awaitUntil` falló en frío con la máquina cargada. Subirlo a 20 s.

**Ronda 2 · PR #23** (APROBADO)
- **Build:** `./gradlew clean assembleDebug test lintDebug assembleRelease` en verde a la primera: 349 tests (353 − 9 de las pantallas de depuración + 5 nuevos), 0 fallos; lint 0 errores y 9 avisos (se van los 2 `InlinedApi` de depuración). CI en verde. Release firmado con la huella de siempre.
- **Cambio 1:** `CoreModule.provideClock()` da un reloj que lee `ZoneId.systemDefault()` en cada `getZone()`. Lo prueba `CoreModuleTest`.
- **Desvío aceptado: `timeannouncer/AnnouncerScheduler.kt`.** Cambiar solo el reloj no bastaba, y el PR arregla dos casos más:
  - El último objetivo se guarda como `Instant`. Antes era hora local: tras pasar a una zona más al oeste, el planificador se quedaba callado tantas horas como la diferencia.
  - Si la zona cambia durante la última espera, recalcula en vez de decir la hora de la zona vieja.
  - La pausa, la alineación y las reglas 1–8 no cambian.
  - 3 tests nuevos; al quitar cada arreglo falla su test.
- **Cambios 2 y 3:** borrados `app/src/debug/**` y sus 2 tests (no queda ninguna referencia en el código ni en Gradle). `awaitUntil` pasa a 20 s.

**Limitaciones conocidas** (no bloquean; quedan para la v2)
- **Atrasar la hora a mano** (misma zona, con la hora automática quitada), con música y la app viva:
  - Alineado: calla hasta que se alcanza el último objetivo ya anunciado.
  - No alineado: la cuenta de música usa la hora del sistema, así que no cuenta lo que se atrasó. Adelantarla, en cambio, adelanta un anuncio.
  - Viene de T3, no lo introduce el PR #23.
  - Se arregla solo al pausar y reanudar, al cambiar un ajuste del anuncio o cuando se alcanza esa hora.
  - Arreglo completo, para la v2: descartar el último objetivo si queda más de 60 s en el futuro (alineado) y contar la música con un reloj monótono (`SystemClock.elapsedRealtime`, no alineado).
- **Fin del horario de verano** (solo en zonas con horario de verano): en modo alineado no se repiten los anuncios de la hora que se repite; ese día calla como mucho una hora. Viene de T3.
- **Cambio de zona en los 30 s anteriores a un anuncio alineado:** si ese instante también es múltiplo en la zona nueva, ese anuncio se salta y suena el siguiente.

**Quedan para la v2** (no bloquean)
- `android.disallowKotlinSourceSets=false`, hasta subir AGP o KSP.
- Voces sin descargar en la lista.
- Costuras `public` de `timeannouncer/`.
- Las 2 limitaciones del PR #20.
- `Album.artist` en recopilatorios.
- `songCount` con entradas ocultas.
- CA-R.8 con Toast.
- Añadir `assembleRelease` sin firmar al CI.

**Prueba final del dueño:** `docs/PRUEBA-FINAL.md`, 30 pasos con el APK release (instalación, permisos, biblioteca, reproducción y notificación, playlists, Decir la hora y los 9 puntos de R8). Recoge también las pruebas pendientes de T2, T3, T4 y T5. Se hace con el APK regenerado tras el merge del PR #23.

**Ramas remotas que sobran:** `feat/T2-player`, `feat/T3-hora`, `feat/T5-ui`, `fix/T3-voz`, `feat/release-signing`, `fix/auditoria-final` (tras el merge) y las `docs/auditoria-*` ya mergeadas.

## Decisiones del dueño

- **2026-11-27 · v1.1:** tras probar la 1.0.0, el dueño pide intervalo de Decir la hora desde 1 minuto (Personalizado 1–180; presets 15/30/60), círculo arrastrable en la barra de progreso de P9, quitar el botón Cola (y P10, que queda inalcanzable), selección múltiple de canciones para agregarlas de una vez a una playlist nueva o existente, y versión 1.1.0 (`versionCode 2`) con APK release nuevo. Equipo: Claude Sonnet 5.5 para todo el código y Claude Opus 5.5 para planificar y auditar, los dos con esfuerzo medio; Command Code, Antigravity y Qoder fuera. Ver SPEC «v1.1» y PLAN §5.
- **2026-11-27 · T5 a Claude Sonnet:** Antigravity se queda sin cuota (~7 días). Claude Sonnet 5.5 (`claude-sonnet-5-5`, esfuerzo medio) ejecuta T5, además de los arreglos de T2 que ya hizo; las skills de T5 pasan a Sonnet. Reparto de la 3c: T3 Command Code, T5 Claude Sonnet. Claude Opus sigue solo planificando y auditando. Ver PLAN §0 y `docs/AGENTS-SKILLS.md`.
- **2026-11-27 · Equipo y pruebas:** Qoder sale del equipo (demasiado lento). T2 pasa a Antigravity (Fase 3b, en paralelo con T4) y T3 y la firma del APK pasan a Command Code (T3 en Fase 3c, en paralelo con T5). Los agentes ya no prueban en emulador: el dueño prueba la app en su teléfono y dice qué falta; los tests unitarios siguen. Ver PLAN §0, §1 regla 9 y §3.3.
- **2026-11-26 · Paletas:** las 3 paletas de Figma (Cobre, Menta, Índigo) van dentro de la app y el usuario elige una en Ajustes generales (P12), junto a Tema; por defecto Cobre; sin color dinámico. El Figma se diseña solo con Cobre (variables Claro/Oscuro); T1 toma los hex de Menta e Índigo de la página Paletas. Ver SPEC §3.3, §4.2 (CA-12.4), §5.4 y PLAN T1/T5 y §4.
