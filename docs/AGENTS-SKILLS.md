# Agentes, modelos y skills de TicTune

Equipo desde el 2026-11-27 (v1.1): dos modelos de Claude, los dos con esfuerzo medio. Command Code, Antigravity y Qoder ya no están en el equipo.

Las skills están instaladas en el repo y cada worktree las trae. Claude las lee de `.claude/skills`. `.agents/skills`, `.commandcode/skills` y `.qoder/skills` quedan de los agentes que salieron; ya nadie las usa.

| Agente | Modelo · esfuerzo | Rol | Skills que debe usar |
|---|---|---|---|
| Claude Opus (Arquitecto/Auditor) | claude-opus-5-5 · medium | SPEC, PLAN, STATUS y auditorías | `code-review`, `android-development` (para auditar arquitectura), `mobile-android-design` (para auditar la UI) |
| Claude Sonnet (ejecutor) | claude-sonnet-5-5 · medium | Todo el código: v1.1 A, v1.1 B, APK release y los arreglos que pidan el Auditor o el dueño | A (intervalo y versión): `android-development`, `tdd` · B (UI): `mobile-android-design`, `android-development`, `tdd` · Player o anuncio, si hiciera falta: `media-playback-footguns` · Datos: `android-data-layer` |

Reparto de la v1.1 (PLAN §5): dos sesiones de Claude Sonnet en paralelo, A en `feat/v1.1-intervalo` y B en `feat/v1.1-ui`. Claude Opus solo planifica y audita; no escribe código de la app.

Por qué encajan:
- **Sonnet · A:** casi todo es lógica pura con reglas (serie del selector, recorte en DataStore), así que va con `tdd`; `android-development` para no salirse del patrón de `core/settings` y `ui/announcer`.
- **Sonnet · B:** `mobile-android-design` para la barra contextual, las filas marcadas y el círculo de la barra con Material 3 y los tokens que ya hay; `android-development` para el estado de la selección en el ViewModel con Hilt; `tdd` para la selección y los textos del Snackbar.
- **Opus · auditoría:** `code-review` para revisar contra la SPEC y las reglas del PLAN.

En la v1: Qoder hizo T1, Antigravity T2, y Command Code el Figma, T4 y T3. Claude Sonnet hizo T5, los arreglos de T2 y T3 y la firma del APK.

Ningún agente prueba en emulador: el dueño prueba la app en su teléfono (PLAN §1 regla 9).

Fuentes (skills.sh):
- `figma/mcp-server-guide@figma-generate-design`
- `wshobson/agents@mobile-android-design`
- `dpconde/claude-android-skill@android-development`
- `new-silvermoon/awesome-android-agent-skills@android-data-layer`
- `maxrave-dev/kotlin-footguns@media-playback-footguns`
- `mattpocock/skills@tdd`
- `mattpocock/skills@code-review`
