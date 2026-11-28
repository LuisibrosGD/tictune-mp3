# TicTune 1.0.0 · Prueba final en el teléfono

La hace el dueño con el **APK release**, sin emulador. Marca cada paso; lo que falle se apunta con el número del paso y una captura, y se corrige en una rama `fix/Tn-…`.

Entre corchetes va lo que comprueba cada paso: criterios de la SPEC (`CA-…`) y los 9 puntos de R8 de la auditoría del PR #19 (`R8-1` a `R8-9`). Un fallo que solo pasa en release y no en debug suele ser de R8: ver «R8» en `docs/RELEASE.md`.

## Antes de empezar

- [ ] Copia la carpeta `C:\Users\USER\.tictune\` (keystore y contraseña) fuera del equipo. Sin ella no se puede actualizar la app instalada.
- [ ] Usa `C:\Users\USER\.tictune\TicTune-1.0.0.apk` **regenerado desde `main` después del merge del PR #23** (arreglos de la auditoría final): comprueba que la fecha es posterior al merge y la huella de `docs/RELEASE.md`. Si ya empezaste con el APK anterior (2026-11-27 22:37), instala el nuevo encima (misma firma, se conservan los datos) y repite los pasos 24 a 30.
- [ ] Ten a mano: auriculares Bluetooth o con cable, otra app de música, un audio para añadir o borrar y, si puedes, alguien que te llame.

## A · Instalación

1. [ ] Desinstala la versión debug. Si tenías una antigua, desaparecen también los iconos «TicTune Player (debug)» y «TicTune Decir la hora (debug)»; las pantallas de depuración ya no existen. Instala el release: queda **un solo icono TicTune**. [R8-1, R8-9]
2. [ ] Ajustes › Acerca de dice **1.0.0**. [R8-9]

## B · Permisos

3. [ ] Primer arranque: sale la pantalla de permisos, no la biblioteca. Permite el audio; en Android 13 o posterior pide después las notificaciones. **Niégalas**: entras igual a Canciones. [CA-1.1–1.3, R8-1]
4. [ ] Con la app en segundo plano, quita el permiso de audio en Ajustes del sistema y vuelve: sale la pantalla de permisos. Niega, toca **Abrir ajustes**, concédelo allí y vuelve: entras a Canciones sin reiniciar. [CA-1.4–1.6]
5. [ ] Vuelve a dar el permiso de notificaciones (lo necesitan los pasos 14–15).

## C · Biblioteca

6. [ ] Canciones: título, artista, duración y **carátula**. Prueba los 3 órdenes (Título sin distinguir tildes, Artista, Recientes). [CA-2.1, CA-2.2, R8-5]
7. [ ] Toca las **4 pestañas**: se marca la correcta y la barra de pestañas solo sale en ellas. Atrás vuelve a Canciones. [R8-2]
8. [ ] Abre **cada pantalla** una vez y comprueba que carga lo correcto y no se cierra: un álbum, un artista (y un álbum desde el artista), una playlist, Buscar, Reproductor, Cola, Ajustes, Carpetas excluidas, Decir la hora y el menú ⋮ de una canción. [CA-3.1, CA-4.1, CA-4.2, R8-4]
9. [ ] Buscar «cancion» (sin tilde) encuentra «Canción»; gira el teléfono y el texto sigue. Entra en un álbum desde los resultados y vuelve: el texto sigue. [CA-7.1, CA-7.3, CA-7.4, CA-G.3]
10. [ ] Añade o borra un audio con la app abierta (descarga uno, o bórralo desde Archivos): la lista cambia sola. [CA-L.2]
11. [ ] Ajustes › Carpetas excluidas: excluye una carpeta. Sus canciones desaparecen de Canciones, Álbumes, Artistas, Buscar y del detalle de playlist. Vuelve a incluirla: reaparecen. **Reescanear** muestra el progreso y avisa al terminar. [CA-12.2, CA-12.3, CA-L.3]
12. [ ] Con música sonando, cambia el tema (Claro/Oscuro/Sistema) y la paleta (Cobre/Menta/Índigo): se aplican al momento, sin cortar la música. [CA-12.1, CA-12.4, CA-G.1, CA-G.3]

## D · Reproducción y notificación

13. [ ] Toca la 5.ª canción de la lista: suena esa y la Cola tiene la lista en el orden visible. **Aleatorio todo** activa el aleatorio y suena. El mini-player sale en las pestañas y en Buscar, no en Reproductor, Cola ni Ajustes. [CA-2.3, CA-2.4, CA-8.1–8.3, R8-3]
14. [ ] Reproductor: la barra salta **al soltar**; Anterior pasados 3 s reinicia la canción y antes va a la anterior; aleatorio y repetir (apagado, todo, una) cambian el icono y hacen lo que dicen al acabar la canción. [CA-9.1–9.4]
15. [ ] Cola: tocar salta; arrastrar reordena sin cortar la canción; deslizar quita (si es la actual, pasa a la siguiente); con aleatorio se ve el orden real. [CA-10.1–10.4]
16. [ ] Notificación con carátula y controles. Prueba los controles desde la notificación, la pantalla bloqueada y los auriculares Bluetooth. Tocar la notificación abre el Reproductor. [CA-13.1–13.3, R8-7]
17. [ ] Pausa: la notificación sigue y se puede descartar. Con música, desconecta los auriculares: se pausa. [CA-13.4, CA-13.5]
18. [ ] Con música, quita TicTune de recientes: sigue sonando. Abre de nuevo, pausa y quítala: desaparece la notificación. [CA-R.4, R8-7]
19. [ ] Con TicTune sonando, pon música en otra app: TicTune se pausa y no vuelve sola. Con navegación GPS hablando: TicTune baja y sube. Si te llaman: se pausa y al colgar vuelve solo si sonaba. [CA-R.5, CA-T.10]

## E · Playlists

20. [ ] Crea una playlist: con el nombre en blanco no deja; con nombre sale arriba y se abre. [CA-5.1, CA-5.2]
21. [ ] Desde el menú ⋮ de una canción, agrégala a la playlist; repítelo: avisa «Ya estaba» y no se duplica. **Nueva playlist** desde el menú la crea con la canción dentro. [CA-6.1–6.3]
22. [ ] En el detalle: arrastra para reordenar, desliza para quitar y toca **Deshacer** (vuelve a su sitio). Reproducir y Aleatorio usan ese orden. Renombra. Una playlist vacía dice «Esta playlist está vacía» con los botones deshabilitados. [CA-5.3–5.6]
23. [ ] **Fuerza la detención** de TicTune (Ajustes del sistema) y ábrela: siguen el tema, la paleta, el orden de Canciones, las playlists y su orden, y los ajustes de Decir la hora. Elimina una playlist: pide confirmación y vuelve a la lista. [CA-2.2, CA-5.3, CA-5.5, CA-11.1, CA-12.1, CA-12.4, R8-6]

## F · Decir la hora

24. [ ] Ajustes › Decir la hora: enciéndelo. El intervalo mínimo es **5 min** (en release no hay 1 min). Cambia el intervalo o la alineación: «Próximo anuncio» cambia al momento. [CA-11.1, CA-11.3, R8-8]
25. [ ] Elige una voz y un volumen, y toca **Probar** sin música: dice la hora actual con esa voz. Vuelve a **Voz predeterminada** y prueba otra vez. [CA-11.2, R8-8]
26. [ ] Con música (intervalo 5 min, alineado): el chip del Reproductor dice «Próximo anuncio …» y coincide con P11. A esa hora la música **baja, habla y vuelve**, sin pausarse. Repítelo con la pantalla apagada. [CA-9.5, CA-9.6, CA-T.8, CA-T.9, R8-8]
27. [ ] Pausa: no habla aunque pase la hora y el chip dice «En pausa». Apágalo: «Apagado». [CA-T.5, CA-T.7]
28. [ ] **Falta de voz:** en Ajustes de voz del sistema quita los datos de voz en español (o elige un motor sin español; si el teléfono no deja, salta 28 y 29). **Fuerza la detención** de TicTune y ábrela: chip «Decir la hora: falta la voz»; en P11, tarjeta con **Instalar voz** (abre el instalador) y **Probar** deshabilitado. [CA-11.4, CA-T.11]
29. [ ] **Recomprobación:** instala la voz, espera a que termine la descarga y vuelve a TicTune **sin forzar la detención**: en un par de segundos la tarjeta desaparece y **Probar** habla. Si volviste antes de que acabara, sal al inicio y vuelve a entrar. [PR #20]
30. [ ] **Cambio de zona horaria:** con música, el anuncio encendido (alineado, 5 min) y **después de haber oído al menos un anuncio**, quita la zona automática y elige una zona **más al oeste** (con la hora más temprana). En menos de 30 s, «Próximo anuncio» pasa a la hora nueva, y el anuncio llega a su hora y dice la hora nueva. Repite con una zona al este. Al terminar, vuelve a poner la zona automática. No cambies la zona en los 30 s anteriores a un anuncio: ese se puede saltar (limitación conocida). Tampoco atrases **la hora** a mano: otra limitación conocida (STATUS, «Fase 4 · auditoría final»). [SPEC §5.1 regla 6]

## Al terminar

- Todo bien: avisa al coordinador y la versión 1.0.0 queda lista.
- Algo falla: número de paso, qué esperabas, qué pasó y una captura. Si solo falla en release, prueba con R8 apagado como indica `docs/RELEASE.md` y guarda el `mapping.txt` de ese build.
