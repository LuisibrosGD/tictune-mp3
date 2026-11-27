# TicTune · APK de release

## Copia de seguridad del keystore (lo primero)

La firma del release está en **`C:\Users\USER\.tictune\`**, fuera del repo:

| Archivo | Qué es |
|---|---|
| `tictune-release.jks` | Keystore (PKCS12) con la clave `tictune`, RSA 4096, válida hasta abril de 2054 |
| `keystore.properties` | Ruta del keystore, alias y **contraseña en texto plano** |

**Haz una copia de seguridad de esa carpeta completa** en un lugar que no sea este equipo (disco externo cifrado o gestor de contraseñas que admita archivos).

- Sin el keystore y su contraseña **no se puede actualizar la app instalada**: Android rechaza un APK firmado con otra clave. Habría que desinstalarla, y se pierden las playlists y los ajustes.
- No hay forma de recuperarlos ni de volver a generar la misma clave.
- No subas la carpeta al repo, no la pegues en un PR ni en un chat: quien la tenga puede firmar actualizaciones de la app.

Huella del certificado (para comprobar que un APK o una copia son los buenos):

```
SHA-256  1C:2F:70:95:93:DE:3C:11:C8:DE:FD:66:B0:46:24:AB:DB:34:6E:73:11:5B:90:A6:56:49:62:DB:D0:60:40:F7
```

## Generar el APK

Hacen falta JDK 17 y el SDK de Android (`platforms;android-37.0`, `build-tools;36.0.0`). En la raíz del repo, desde `main` actualizado:

```powershell
.\gradlew.bat assembleRelease
```

Sale en `app\build\outputs\apk\release\app-release.apk`. Compruébalo y guárdalo con su versión:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\apksigner.bat" verify --print-certs app\build\outputs\apk\release\app-release.apk
Copy-Item app\build\outputs\apk\release\app-release.apk "$env:USERPROFILE\.tictune\TicTune-1.0.0.apk"
```

La huella SHA-256 que imprime `apksigner` debe ser la de arriba (la escribe sin `:` y en minúsculas).

## De dónde sale la firma

El build toma la ruta de `keystore.properties` del primero de estos que esté definido:

1. propiedad de Gradle `TICTUNE_KEYSTORE_PROPERTIES` (`-PTICTUNE_KEYSTORE_PROPERTIES=<ruta>`);
2. variable de entorno `TICTUNE_KEYSTORE_PROPERTIES`;
3. `~/.tictune/keystore.properties` (en Windows, `%USERPROFILE%\.tictune\keystore.properties`).

Usa una ruta absoluta en 1 y 2. El formato está en `keystore.properties.example`.

Si falta el archivo, alguna de sus cuatro claves o el keystore (por ejemplo, en el CI), el build **no falla**: genera `app-release-unsigned.apk` y avisa con `TicTune: el APK release queda SIN FIRMAR (motivo)`. Ese APK no se puede instalar. Si la contraseña o el alias son incorrectos, el build sí falla.

## En otro equipo

Copia la carpeta `.tictune` de tu copia de seguridad a la carpeta de usuario. `storeFile` es relativo, así que no hay que editar nada.

Solo para **empezar de cero** (una app que nadie tiene instalada), se crea un keystore nuevo así; `keytool` pide la contraseña por teclado:

```powershell
New-Item -ItemType Directory -Force "$env:USERPROFILE\.tictune"
keytool -genkeypair -keystore "$env:USERPROFILE\.tictune\tictune-release.jks" -storetype PKCS12 -alias tictune -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=TicTune, O=TicTune"
```

Después crea `keystore.properties` a partir de la plantilla, con la misma contraseña en `storePassword` y `keyPassword`, y actualiza la huella de este documento.

## Publicar una versión nueva

1. En `app/build.gradle.kts`, sube `versionCode` (entero, siempre mayor que el anterior) y `versionName`.
2. Genera, verifica y copia el APK como arriba.
3. Instálalo encima de la versión anterior: se conservan los datos.

## Instalar en el teléfono

La primera vez, **desinstala antes la versión debug**: tiene otra firma y Android no deja instalar el release encima (se pierden sus playlists y ajustes). Luego pasa el APK al teléfono y ábrelo, o con depuración USB:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install "$env:USERPROFILE\.tictune\TicTune-1.0.0.apk"
```

El release no lleva las pantallas de depuración ni el intervalo de anuncio de 1 minuto (mínimo 5).

## R8 (minify y shrinkResources)

El release va reducido y ofuscado con R8. Las reglas salen de las propias librerías (Hilt, Room, Media3, DataStore, Navigation, kotlinx.serialization, coroutines) más `app/proguard-rules.pro`. Los tests no ejecutan el código reducido, así que **cada release se prueba en el teléfono**.

- **Si algo falla en release y no en debug:** pon `isMinifyEnabled = false` e `isShrinkResources = false` en `app/build.gradle.kts`, vuelve a generar e instala encima (misma firma). Si así funciona, falta una regla en `proguard-rules.pro`.
- **Leer una traza de error ofuscada:** hace falta `app\build\outputs\mapping\release\mapping.txt` de ese mismo build. Guárdalo si vas a repartir la versión (el siguiente build lo sobrescribe).

  ```powershell
  & "$env:LOCALAPPDATA\Android\Sdk\cmdline-tools\latest\bin\retrace.bat" app\build\outputs\mapping\release\mapping.txt traza.txt
  ```
