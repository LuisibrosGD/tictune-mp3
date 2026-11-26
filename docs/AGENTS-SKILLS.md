# Agentes, modelos y skills de TicTune

Las skills están instaladas en el repo (`.agents/skills`, `.claude/skills`, `.qoder/skills`, `.commandcode/skills`), así que cada worktree las trae. Antigravity las lee de `.agents/skills`.

| Agente | Modelo · esfuerzo | Rol | Skills que debe usar |
|---|---|---|---|
| Claude (Arquitecto/Auditor) | claude-opus-5-5 · high | SPEC, PLAN, auditorías | `code-review`, `android-development` (para auditar arquitectura), `mobile-android-design` (para auditar Figma/UI) |
| Command Code | deepseek/deepseek-v4.1-flash · max | Figma (Fase 2), T4 biblioteca + playlists | Fase 2: `figma-generate-design`, `mobile-android-design` · T4: `android-data-layer`, `tdd` |
| Qoder | DeepSeek-Flash · high | T1 base, T2 player, T3 TimeAnnouncer, firma del APK | `android-development`, `media-playback-footguns`, `tdd` |
| Antigravity | gemini-4-hydrogen-high | T5 UI en Compose | `mobile-android-design`, `android-development` |

Fuentes (skills.sh):
- `figma/mcp-server-guide@figma-generate-design`
- `wshobson/agents@mobile-android-design`
- `dpconde/claude-android-skill@android-development`
- `new-silvermoon/awesome-android-agent-skills@android-data-layer`
- `maxrave-dev/kotlin-footguns@media-playback-footguns`
- `mattpocock/skills@tdd`
- `mattpocock/skills@code-review`
