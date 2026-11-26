# Estado de TicTune

Lo actualiza el Auditor (Claude). Cada agente debe releerlo antes de trabajar.

| Fase / tarea | Dueño | Estado | Notas |
|---|---|---|---|
| Fase 0: preparación | Plancito | Hecha | repo, entorno, modelos, Figma MCP y skills verificados por los 4 agentes |
| Fase 1: SPEC + PLAN | Claude | Hecha | [PR #1](https://github.com/LuisibrosGD/tictune-mp3/pull/1), [PR #2](https://github.com/LuisibrosGD/tictune-mp3/pull/2) (sin coautores) |
| Fase 2: Figma | Command Code | En curso | Paso A hecho: página Paletas con Cobre (`13:2`), Menta (`16:2`) e Índigo (`16:344`). Paso B: sistema y pantallas solo con Cobre |
| T1 Base | Qoder | Pendiente | |
| T2 Player | Qoder | Pendiente | |
| T3 TimeAnnouncer | Qoder | Pendiente | |
| T4 Biblioteca + playlists | Command Code | Pendiente | |
| T5 UI | Antigravity | Pendiente | |
| Fase 4: auditoría final + APK | Claude / Qoder | Pendiente | |

Figma: https://www.figma.com/design/KnW6xrlkxDpx70dK54zwra (file key `KnW6xrlkxDpx70dK54zwra`)

## Decisiones del dueño

- **2026-11-26 · Paletas:** las 3 paletas de Figma (Cobre, Menta, Índigo) van dentro de la app y el usuario elige una en Ajustes generales (P12), junto a Tema; por defecto Cobre; sin color dinámico. El Figma se diseña solo con Cobre (variables Claro/Oscuro); T1 toma los hex de Menta e Índigo de la página Paletas. Ver SPEC §3.3, §4.2 (CA-12.4), §5.4 y PLAN T1/T5 y §4.
