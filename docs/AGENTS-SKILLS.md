# Agentes, modelos y skills de TicTune

Las skills están instaladas en el repo (`.agents/skills`, `.claude/skills`, `.commandcode/skills`), así que cada worktree las trae. Antigravity las lee de `.agents/skills`. `.qoder/skills` queda de cuando Qoder estaba en el equipo (hizo T1); ya nadie la usa.

| Agente | Modelo · esfuerzo | Rol | Skills que debe usar |
|---|---|---|---|
| Claude (Arquitecto/Auditor) | claude-opus-5-5 · high | SPEC, PLAN, auditorías | `code-review`, `android-development` (para auditar arquitectura), `mobile-android-design` (para auditar Figma/UI) |
| Command Code | deepseek/deepseek-v4.1-flash · max | Figma (Fase 2), T4 biblioteca + playlists, T3 TimeAnnouncer, firma del APK (Fase 4) | Fase 2: `figma-generate-design`, `mobile-android-design` · T4: `android-data-layer`, `tdd` · T3: `tdd`, `media-playback-footguns`, `android-development` · Fase 4: `android-development` |
| Antigravity | gemini-4-hydrogen-high | T2 player, T5 UI en Compose | T2: `media-playback-footguns`, `android-development`, `tdd` · T5: `mobile-android-design`, `android-development` |

Por qué encajan:
- **Antigravity · T2:** `media-playback-footguns` cubre lo difícil de T2 (foco de audio, atenuación, cola con aleatorio, ciclo de vida del servicio); `android-development` da la estructura con Hilt, que vuelve a usar en T5; `tdd` para la cola, los índices y `AudioFocusController`.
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
