Battle Royale Plugin Roadmap (1.21.8)

Target platform
- Server: PaperMC API 1.21.x (tested on 1.21.8)
- Java: 21 (LTS)
- Build: Gradle (Kotlin DSL) or Maven; choose one in v1

Guiding principles
- Ship playable MVP quickly, then iterate with QoL and depth.
- Keep commands, permissions, and configs stable across versions.
- Prefer async operations for world IO and heavy tasks.
- Validate aggressively; fail with actionable messages.

Versioning
- v1: MVP (core gameplay loop and arena setup)
- v2: Complete experience (loot, airdrops, QoL, stats)
- v3: Full feature set (teams, advanced config, polish)

Milestone v1 — MVP

Goals
- Single-server Battle Royale playable end-to-end for one arena.
- Admin can configure locations, flow, and spawns in-game.
- Players can join, start, play, and complete a match.
 - Players cannot break/place blocks (spectators too); admins can bypass.

Step-by-step
1) Project setup
   - [x] Initialize build (Gradle), Paper API 1.21.x dependency, Java 21 toolchain.
   - [x] Add `plugin.yml`, base package; basic logging on enable/disable.
   - [x] Establish permissions: `hg.player`, `hg.admin`.
   - [x] Libraries declared:
     - [x] Paper API (compileOnly)
     - [x] Kyori Adventure MiniMessage
     - [x] Incendo Cloud (paper) (in use for commands & tab-complete)
     - [x] Bukkit YamlConfiguration (persistence)
     - [x] SQLite JDBC + Jdbi 3 (DB ready for stats)
     - [x] Gradle Shadow plugin
     - [x] JUnit 5, Mockito (tests scaffold later)

2) Domain + services
   - [x] Models: Arena (basic fields: world, lobby, end, spectator, spawns, flags).
   - [x] Services: ArenaRegistry; basic validation logic in command.
   - [x] Service: MatchService (lobby, steps, win, airdrops).
   - [ ] Services: FlowService, TeleportService (future).
   - [x] Persistence: YAML for arenas/flows.

3) Core commands (players)
   - [x] `/hg help`, `/hg version`, `/hg list`, `/hg status <arena>`
   - [x] `/hg join <arena>`, `/hg leave`

4) Core commands (admin)
   - [x] `/hg start <arena>`, `/hg stop <arena>`, `/hg restart <arena>`
   - [x] `/hg <arena> setlobby`, `/hg <arena> setend`, `/hg <arena> setspectator`
   - [x] Spawn: `/hg <arena> spawn add|list|remove|clear`
   - [~] Flow: minimal (`flow center here`, `flow default`)
   - [x] Validate: `/hg <arena> validate`
   - [x] Enable/disable/lock/unlock; admin TP to map/lobby/end
   - [x] Tuning: `/hg <arena> lobby minplayers <n>`, `/hg <arena> lobby countdown <s>`, `/hg <arena> grace <s>`
   - [x] Persistence admin: `/hg save`, `/hg reload`

5) Match loop
   - [x] Lobby countdown; min/max players enforcement (defaults; force via restart).
   - [x] WorldBorder center + radius per step; shrink timing (default flow).
   - [x] Grace period support (defaults) and PvP toggle during grace.
   - [x] Win detection (last alive) and end teleport/cleanup.
   - [x] Block break/place prevention for participants and spectators.

6) Feedback + HUD (minimal)
   - [x] Chat messages for user feedback in commands.
   - [x] Actionbar for lobby countdown.
   - [x] Minimal sidebar scoreboard (state, players/alive, step/countdown).
   - Libraries: Adventure BossBar/ActionBar; optional FastBoard for scoreboards.

7) Testing & docs
   - [x] Manual checklist for join/start/flow/shrink/victory (see README).
   - [x] Document install, perms, basic setup in README.

Acceptance criteria
- Admin can configure an arena and run a full match without errors.
- Players can join/leave; last player wins; teleports work.
- Border shrinks according to steps; no critical TPS dips.
 - Block break/place is consistently prevented outside admin bypass.

8) Persistence
   - [x] YAML persistence for arenas & flow; load on enable, save on disable and after admin edits.

9) Stats (initial)
   - [x] SQLite + Jdbi table for player stats
   - [x] Increment kills/deaths on PvP death; wins on match end
   - [x] `/hg top <wins|kills|deaths|elo> [limit]` leaderboard

Milestone v2 — More Complete

Goals
- Add loot and airdrops systems with in-game editors.
- Improve QoL (signs, autostart, spectator controls) and HUD.
- Introduce stats and basic leaderboards.

Step-by-step
1) QoL and lobby
   - [x] Signs: joinsign/leavesign/spectatesign; clearsigns/unsign.
   - [x] Queue controls: `queue open|close`.
   - [x] Autostart `<on|off>`; lobby `minplayers`/`countdown` overrides.
   - [x] Lobby `maxplayers` override.
   - [x] Countdown resets to original on new join during lobby.

2) Spectator
   - [x] `/hg spectate <arena>`, `spectate off`, `spectate speed`.
   - [x] Damage immunity while spectating; flight handling fixes.
   - [x] `follow <player>` (spectator QoL).
   - [x] Hidden from in-game players (invisible + hidePlayer); nametag hidden; no collision.

3) HUD + runtime tools
   - [x] Scoreboard and Actionbar toggles per arena; queue state on scoreboard.
   - [x] Bossbar (lobby + running; step and next-drop ETA).
   - [x] `/hg broadcast <arena> <msg>`, `/hg title <arena> <msg>`.
   - [x] `/hg pause <arena>`, `/hg resume <arena>`, `skipstep`.
   - Libraries: FastBoard (stable scoreboard impl), PlaceholderAPI softdepend for placeholders.
   - [x] Lobby/spectator Hotbar GUI with quick actions and teleport menu.
   - [x] Spectators hidden from in-game players (invisible + hidePlayer).
   - [x] Per-player HUD toggle (scoreboard/bossbar/actionbar) via HUD menu.
   - [x] Teleport GUI pagination and follow shortcut.
   - [x] `/hg hud` command to open the HUD menu anywhere.
   - [x] Per-player HUD toggle (scoreboard) via hotbar.
   - [x] Teleport GUI pagination and follow shortcut.

4) Loot (chests)
   - [x] Tiers/items CRUD; profiles with tier rolls.
   - [x] Chest bind/unbind/info; refill (throttled); preview; validate.
   - [x] World scan for candidate chests (around flow center).
   - [x] Mass-bind containers to a profile and refill.
   - [x] Randomized item slots on fill/refill for variety.
   - [x] Perf: throttled refill; generation lightweight.

5) Airdrops
   - [x] Tiers/items/profiles; locations; manual spawn/spawnhere; validate.
   - [x] Interval scheduling during matches; height/speed settings; enable/disable.
   - [x] Border-aware/safe ground placement.
   - [x] Hologram markers (optional, built-in ArmorStand marker).
   - [x] Next-drop ETA surfaced on HUD.

6) Stats
   - [x] Track wins, kills, deaths; show `/hg top`.
   - [x] `/hg stats [player]`; basic playtime accumulation.
   - [x] Admin tools: `resetstats`, `stats set`, `elo` compute.
   - [x] SQLite backend (Jdbi).
   - Libraries: SQLite JDBC (xerial), Jdbi 3 (or jOOQ/ORMLite) for DB access; Caffeine for caching.

7) Persistence & safety
   - [x] Autosave + backups with retention (configurable).
   - [ ] Config migration/versioning. (defer to v3)
   - [x] Robust messages: MessageService + reload; core commands externalized.
   - [x] More `validate` checks (flow, loot profiles vs tiers, airdrop enabling/locations).
   - [x] Folia-friendly scheduler (GlobalRegionScheduler) for periodic tasks.

8) Flow editor (complete)
   - [x] Centers: add/list/remove/clear/choose/preview; randomize toggle
   - [x] Steps: list/add/insert/remove/reorder/edit (radius, wait, shrink, final)

Acceptance criteria
- Loot and airdrops are configurable and functional in live matches.
- Spectator features and HUD toggles work without conflicts.
- Stats persist across restarts; leaderboards display correctly.
- [x] Status/list summaries; `who` commands added.
- [x] Bossbar and scoreboard present important state (queue, step, next-drop).
 - [x] Flows can be created/edited in-game; randomizable centers supported.
 - [x] Spectators are not visible to in-game players and cannot interfere.
 - [x] Lobby and spectator GUIs enable quick actions and navigation.

Status
- v2 is feature-complete and production-ready. Remaining polish is message coverage edge-cases and (optionally) using Folia scheduling for match timers (already used for autosave/backups).

Milestone v3 — Full Feature Set

Goals
- Finalize teams UX, arena ops, import/export, and production polish for live deployments.

Remaining work by area

**Teams polish**
- [x] Localised feedback for team create/invite/join/kick/leave/disband.
- [x] Permissions breakdown + `/hg help team` section.
- [x] Team prompts in lobby/spectate HUD (show team status, quick join).

**Advanced configuration**
- [x] Additional toggles: per-step grace overrides, block whitelist/blacklist, spectator-specific rules.
- [x] `/hg <arena> config advanced ...` helpers + validation.
- [x] Docs/examples covering rule combinations and defaults.

**Arena management + import/export**
- [ ] `/hg arena create/delete/rename/clone/info/select` UX improvements (confirmation, tab completion, status messages).
- [ ] Export/import commands (YAML bundle per arena, safe file handling, conflict detection).
- [ ] Optional WorldEdit integration for selecting regions/spawns.
- **Next priority:** implement `/hg arena export <name>` + `/hg arena import <file>` workflow, including collision checks and success/error messages.

**Developer polish**
- [~] Finish message externalization (remaining admin/loot/airdrop outputs) and add localisation guidance.
- [ ] `/hg help` tree + permissions matrix doc (README + in-game).
- [ ] Structured logging + `/hg debug` command for tracing events/matches.
- [ ] PlaceholderAPI docs in README (already implemented; keep synced).

**Performance & compatibility**
- [ ] Folia-safe scheduling for match timers/HUD ticks (reuse Scheduler with GRS or FoliaLib).
- [ ] Optional tick-rate/IO tuning configs; guidelines for 50–100 player arenas.

**Developer operations (optional)**
- [ ] bStats metrics toggle + privacy note.
- [ ] Release packaging checklist (manual for now; CI later if desired).

V3 tracking checklist
- Teams UX/permissions polish
- Advanced config extras
- Arena import/export + WorldEdit support
- Help tree & docs refresh
- Folia scheduling for match timers/HUD ticks
- Message externalization completion
- PlaceholderAPI docs (✔)

Acceptance criteria
- Full command set implemented and documented.
- Teams gameplay stable; world resets reliable and safe.
- Smooth performance with 50–100 players per arena (target server-dependent).

Testing plan (ongoing)
- Unit tests: config parsing, flow validation, loot roll distribution.
- Manual scenarios: high-concurrency join/leave; step transitions; airdrop stress.
- Load test: spawn entities/items; monitor TPS and memory.

Risks & mitigations
- World IO lag: use async where possible; throttle and batch operations.
- Config drift: apply schema versioning and migration steps.
- Permission complexity: generate a permissions reference and defaults.

Deliverables per milestone
- Updated README + commands reference.
- Example configs and quick-start guide.
- Release artifact (JAR) and changelog.
Recommended libraries (summary)
- Core/runtime: Paper API; Kyori Adventure + MiniMessage; Incendo Cloud (paper); Jackson + YAML or Configurate 4; Shadow plugin.
- Testing: JUnit 5; Mockito; MockBukkit.
- Data/perf: SQLite JDBC; Jdbi 3; Caffeine.
- HUD/UI: Adventure BossBar/ActionBar; FastBoard (scoreboard); Triumph GUI or RyseInventory (menus); PlaceholderAPI (softdepend).
- World/tools: WorldEdit (softdepend); WorldGuard (softdepend) for region protection synergy; Item-NBT-API; DecentHolograms or HolographicDisplays (softdepend) via adapter; FoliaLib; bStats.
