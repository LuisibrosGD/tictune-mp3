# Agentes, modelos y skills de TicTune

Las skills están instaladas en el repo (`.agents/skills`, `.claude/skills`, `.commandcode/skills`), así que cada worktree las trae. Claude Sonnet las lee de `.claude/skills`; Antigravity, de `.agents/skills`. `.qoder/skills` queda de cuando Qoder estaba en el equipo (hizo T1); ya nadie la usa.

| Agente | Modelo · esfuerzo | Rol | Skills que debe usar |
|---|---|---|---|
| Claude (Arquitecto/Auditor) | claude-opus-5-5 · high | SPEC, PLAN, auditorías | `code-review`, `android-development` (para auditar arquitectura), `mobile-android-design` (para auditar Figma/UI) |
| Command Code | deepseek/deepseek-v4.1-flash · max | Figma (Fase 2), T4 biblioteca + playlists, T3 TimeAnnouncer, firma del APK (Fase 4) | Fase 2: `figma-generate-design`, `mobile-android-design` · T4: `android-data-layer`, `tdd` · T3: `tdd`, `media-playback-footguns`, `android-development` · Fase 4: `android-development` |
| Claude Sonnet (ejecutor) | claude-sonnet-5-5 · medium | Arreglos de la ronda 2 de T2, T5 UI en Compose | T2: `media-playback-footguns`, `android-development`, `tdd` · T5: `mobile-android-design`, `android-development` |
| Antigravity | gemini-4-hydrogen-high | T2 player (hecha; sin cuota hasta ~2026-12-04) | T2: `media-playback-footguns`, `android-development`, `tdd` |

Reparto de la Fase 3c: T3 Command Code, T5 Claude Sonnet. Claude Opus sigue solo planificando y auditando.

Por qué encajan:
- **Antigravity · T2:** `media-playback-footguns` cubre lo difícil de T2 (foco de audio, atenuación, cola con aleatorio, ciclo de vida del servicio); `android-development` da la estructura con Hilt; `tdd` para la cola, los índices y `AudioFocusController`.
- **Claude Sonnet · T5:** `mobile-android-design` para llevar el Figma aprobado a Compose con Material 3 (tokens, componentes, estados, previews claro/oscuro); `android-development` para el patrón `XRoute`/`XScreen`/`XViewModel` con Hilt que ya usa la base.
- **Command Code · T3:** casi toda T3 es lógica pura con reglas (frases, horario, temporizador), así que `tdd` va primero, como ya hace en T4. `media-playback-footguns` sirve para el foco transitorio con atenuación del TTS y `android-development` para el `@Singleton` con Hilt y el ciclo de vida de `TextToSpeech`.
- **Command Code · Fase 4:** `android-development` para `signingConfigs` y las reglas de R8.

Ningún agente prueba en emulador: el dueño prueba la app en su teléfono (PLAN §1 regla 9).

Fuentes (skills.sh):
- `figma/mcp-server-guide@figma-generate-design`
- `wshobson/agents@mobile-android-design`
- `dpconde/claude-android-skill@android-development`
- `new-silvermoon/awesome-android-agent-skills@android-data-layer`
- `maxrave-dev/kotlin-footguns@media-playback-footguns`
- `mattpocock/skills@tdd`
- `mattpocock/skills@code-review`
