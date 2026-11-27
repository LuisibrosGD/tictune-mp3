# TicTune

Reproductor de música para Android (Kotlin + Jetpack Compose + Media3) que anuncia la hora en voz alta cada cierto intervalo mientras suena la música.

- Especificación: `docs/SPEC.md`
- Plan de tareas: `docs/PLAN.md`
- Estado: `docs/STATUS.md`

## Release

`./gradlew assembleRelease` genera el APK firmado si existe `~/.tictune/keystore.properties`; si no, queda sin firmar. Cómo se firma, se respalda el keystore y se publica una versión: `docs/RELEASE.md`.
