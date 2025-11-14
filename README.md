# BattleRoyaleV4 Plugin

BattleRoyaleV4 is a Paper 1.21.8 Battle Royale mini-game plugin targeting Java 21. It ships with Cloud commands, YAML persistence, SQLite stats via Jdbi, spectator QoL, loot/airdrop editors, and a Folia-friendly scheduler.

## Requirements

- Java 21 JDK
- PaperMC 1.21.8 (or latest 1.21.x build)
- Gradle wrapper (included) for building

## Building

```bash
./gradlew shadowJar
```

Artifacts are produced in `build/libs/BattleRoyale-0.1.0-v1.jar`.

## Installation

1. Build the jar (or download from releases when available).
2. Drop the jar into your Paper server's `plugins/` directory.
3. Start the server once to create the plugin data folders.
4. Configure arenas using `/hg` commands (see below).

## Permissions

| Permission   | Default | Description |
|--------------|---------|-------------|
| `hg.player`  | true    | Allows players to use `/hg join`, `/hg leave`, `/hg spectate`, `/hg stats`, `/hg top`, etc. |
| `hg.admin`   | op      | Grants access to all admin commands (`/hg start`, `/hg <arena> setlobby`, `/hg loot ...`, `/hg airdrop ...`, etc.). |

## Quick Start

1. Create or select a world to host the arena.
2. Use `/hg arena create <name>` to create a new arena profile.
3. Stand in the arena world and run `/hg <arena> setworld`.
4. Set lobby, end, spectator, and spawn points with `/hg <arena> setlobby`, `/hg <arena> setend`, `/hg <arena> setspectator`, and `/hg <arena> spawn add`.
5. Configure flow centers and steps (`/hg <arena> flow center here`, `/hg <arena> flow step add ...`).
6. Add loot tiers/profiles, bind chests, configure airdrops if desired.
7. Validate with `/hg <arena> validate`.
8. Enable (`/hg <arena> enable`) and let players `/hg join <arena>`.
9. Use `/hg arena select <name>` to set a working arena so other admin commands can omit the `<arena>` argument; confirm the selection with `/hg arena context`.

## Advanced Configuration

- Block editing rules:
  - `/hg <arena> config blockwhitelist add <material>` lets you permit specific blocks even when `block-break` is off.
  - `/hg <arena> config blockblacklist add <material>` lets you forbid specific blocks even when `block-break` is on.
  - `/hg <arena> config advanced validate` highlights misconfigurations (e.g., disabled breaking with an empty whitelist).
- Spectator rules:
  - `/hg <arena> config advanced spectate pickup <on|off>` toggles whether spectators can pick up loot.
  - `/hg <arena> config advanced spectate interact <on|off>` governs drops/inventory clicks.
- Step-specific grace:
  - `/hg <arena> flow step grace <index> <seconds|inherit>` overrides the default grace period as soon as that step starts shrinking.

Example combinations:

1. **Build review mode** – Disallow block breaking globally but whitelist scaffolding: `/hg arena config block-break off` followed by `/hg arena config blockwhitelist add scaffolding`.
2. **Mid-game rush** – Set arena grace to 20s but shorten the final ring grace to 5s: `/hg arena grace 20` and `/hg arena flow step grace 4 5`.
3. **Spectator highlight reels** – Allow spectators to click inventories but block pickups: `/hg arena config advanced spectate pickup off` and `/hg arena config advanced spectate interact on`.

## Manual Test Checklist

- [ ] Players can `/hg join <arena>`, get teleported to lobby, receive lobby hotbar items.
- [ ] Autostart triggers once min players reached; countdown resets when a new player joins.
- [ ] `/hg start`, `/hg stop`, `/hg restart` behave correctly.
- [ ] Spectators cannot interact with items, can't be seen by active players, and hotbar GUI works (teleport, speed, spectate off).
- [ ] Loot flow: chests bind, refill, and randomize slots as configured.
- [ ] Airdrops spawn within border and respect hologram/interval settings.
- [ ] Stats increment wins/kills/deaths correctly; `/hg stats` and `/hg top` show data.
- [ ] Teams: create/invite/join/kick/leave/disband works; friendly fire obeys toggle; team wins credit all members.
- [ ] Advanced rules: toggling PVP, block break, hunger, natural regen, etc., apply immediately.
- [ ] PlaceholderAPI placeholders resolve (`/papi parse me "%br_player_wins%"`).
- [ ] Persistence: reload server and ensure arenas, loot, teams, and stats survive restarts.

## Command Reference

See `commands.md` for a full breakdown of Cloud commands grouped by arena/loot/airdrop/runtime/stat/team features.

## Support & Future Work

- v3 roadmap includes advanced config toggles, import/export, localisation, Folia scheduler coverage, and optional developer operations.
- Issues and contributions are welcome; please include server logs and reproduction steps when reporting bugs.
