# Battle Royale Commands (Study Draft)

This document describes the intended behavior of each command. Use it as a design reference while building the plugin. Arguments in angle brackets are required; items in square brackets are optional.

Conventions

- `<arena>`: Arena identifier (unique name).
- `<flow>`: Game-flow profile name for an arena.
- `<tier-name>` / `<profile-name>`: Loot/airdrop tier or profile names.
- `<index>`: 1-based index shown by list commands.
- `<material>`: Item/material id.
- `<on|off>` and `<true|false>`: Boolean toggles.

Permissions (suggested)

- Player commands: default to all players unless noted.
- Admin commands: require a permission such as `hg.admin` (adjust to your scheme).

Gameplay Rules

- Players cannot break or place blocks in arena worlds during lobby, match, or spectate. Admins with proper permissions may bypass.
- Spectators are adventure-mode with flight and cannot interact with blocks except where explicitly allowed (e.g., opening airdrop crates if enabled).

## Player Commands

- `/hg help` — Show a short help menu with main commands and hints.
  - Behavior: Prints categories and directs to more detailed help.

- `/hg version` — Show plugin name, version, and authors.
  - Behavior: Includes build hash/date if available.

- `/hg list` — List available arenas with status and player counts.
  - Behavior: Show enabled/disabled, joinable/locked, current phase.

- `/hg status <arena>` — Show status of a specific arena.
  - Behavior: Displays phase, players/spectators, countdowns, current flow/step.

- `/hg status all` — Show summary status for every arena.
  - Behavior: One-line per arena with key info.

- `/hg join <arena>` — Join the specified arena’s queue/lobby.
  - Behavior: Validates joinability (enabled, unlocked, capacity). Teleports to arena lobby on success.
  - Errors: Already in a match/spectating; arena locked/full/disabled.

- `/hg joinrandom` — Join a random joinable arena.
  - Behavior: Picks an arena with space; prefers ones near min players.

- `/hg leave` — Leave current queue/match/spectate.
  - Behavior: Always works. In-match: mark eliminated and teleport to arena end. Spectate: teleport to end/lobby. In queue: return to global lobby.

- `/hg spectate <arena>` — Enter spectator mode for an arena.
  - Behavior: Teleports to spectator spawn, sets adventure + flight. Deny if currently playing.

- `/hg spectate off` — Exit spectator mode.
  - Behavior: Teleports to global lobby or previous location.

- `/hg follow <player>` — While spectating, follow a player.
  - Behavior: Teleports and tracks target; cancels on leave or target death.

- `/hg spectate speed <1-10>` — Adjust spectator fly speed.
  - Behavior: Clamps to range; persists per session.

- `/hg stats` — Show your personal stats.
  - Behavior: Totals such as wins, kills, deaths, K/D, playtime, ELO.

- `/hg stats <player>` — Show another player’s stats.
  - Behavior: Same fields; permission may gate visibility for offline players.

- `/hg top <stat> [page]` — Show leaderboards by stat.
  - Behavior: Supports `wins|kills|kd|elo|time` etc.; paginated.

- `/hg who <arena>` — List current players and spectators.
  - Behavior: Includes counts and notable flags (alive/eliminated).

- `/hg lobby` — Teleport to global lobby (if set).
  - Behavior: Safe teleport; denied if unsafe or during forced phases.
- `/hg hud` — Open your personal HUD menu to toggle scoreboard/bossbar/actionbar.
  - Behavior: Works anywhere (even outside arenas); settings persist across sessions.

## Admin/Arena Control

- `/hg start <arena>` — Force start the match countdown.
  - Behavior: Skips lobby wait; requires min players or overrides with warning.

- `/hg stop <arena>` — Hard stop a running game.
  - Behavior: Ends match immediately, teleports participants to end location.

- `/hg restart <arena>` — Stop, reset, and return to lobby-ready state.
  - Behavior: Resets world state/entities/internals before reopening.

- `/hg <arena> tp <map|lobby|end>` — Teleport admin to a key location.
  - Behavior: Map uses current/selected center; lobby/end use saved points.

- `/hg skipstep <arena>` — Jump to next flow step.
  - Behavior: For testing; applies shrink/phase transitions instantly.

- `/hg force add <arena> <player>` — Force a player into an arena.
  - Behavior: Bypasses locks and capacity if configured.

- `/hg force remove <arena> <player>` — Force a player out of an arena.
  - Behavior: Teleports to end or global lobby; clears state.

- `/hg forcekill <player>` — Eliminate a player immediately.
  - Behavior: Marks eliminated, triggers drops/death handling for testing.

- `/hg <arena> enable` — Enable an arena.
  - Behavior: Arena can be joined; appears in `/hg list`.

- `/hg <arena> disable` — Disable an arena.
  - Behavior: Kicks players to end; hides from join unless admin.

- `/hg <arena> lock` — Prevent further joins.
  - Behavior: Existing players stay; queue closed.

- `/hg <arena> unlock` — Allow joins again.
  - Behavior: Respects capacity and enabled state.

- `/hg <arena> reset` — Reset world, entities, chests, and state.
  - Behavior: Clears running match; reinitializes arena cleanly.

- `/hg <arena> validate` — Validate arena configuration.
  - Behavior: Checks spawns, centers, steps, signs, locations; prints issues.

- `/hg <arena> validate verbose` — Detailed validation with suggestions.
  - Behavior: Includes fixes/tips and missing data details.

- `/hg <arena> joinsign` — Bind the targeted sign as join sign.
  - Behavior: Writes metadata and updates text.

- `/hg <arena> leavesign` — Bind the targeted sign as leave sign.
  - Behavior: Writes metadata and updates text.

- `/hg <arena> spectatesign` — Bind the targeted sign as spectate sign.
  - Behavior: Writes metadata and updates text.

- `/hg <arena> clearsigns` — Remove all signs for this arena.
  - Behavior: Unbinds and restores sign text.

- `/hg <arena> unsign` — Unbind the targeted sign.
  - Behavior: Removes association from the looked-at sign.

- `/hg <arena> setspectator` — Set the spectator spawn point.
  - Behavior: Spectators use adventure mode with flight allowed.

- `/hg <arena> setlobby` — Set arena lobby location.
  - Behavior: Used for pregame waiting and join teleport.

- `/hg <arena> setend` — Set arena end/exit location.
  - Behavior: Used for elimination and victory teleports.

- `/hg <arena> setworld <world>` — Bind a world to the arena.
  - Behavior: Saves world reference used for resets/teleports.

- `/hg <arena> export` — Export arena config to a file.
  - Behavior: Creates a JSON/YAML snapshot for backup/migration.

- `/hg arena import <file|world>` — Import an arena from a file or world.
  - Behavior: Registers new arena based on data.

- `/hg arena list` — List all arenas with status.
  - Behavior: Shows enabled/disabled, player counts, and current phase.

- `/hg arena create <arena>` — Create a new arena shell.
  - Behavior: Registers arena with defaults; requires world binding.

- `/hg arena delete <arena>` — Delete an arena.
  - Behavior: Requires confirmation; removes config and bindings.

- `/hg arena rename <arena> <new-name>` — Rename an arena.
  - Behavior: Updates references and saved data.

- `/hg arena clone <arena> <new-name>` — Duplicate an arena.
  - Behavior: Copies settings/flows to a new arena entry.

- `/hg arena info <arena>` — Show full arena configuration summary.
  - Behavior: Locations, flows, toggles, counts.

- `/hg arena select <arena>` — Set active context for subcommands.
  - Behavior: Allows omitting `<arena>` in subsequent commands.

## Queue and Lobby Behavior

- `/hg <arena> queue open|close` — Toggle joinability for an arena.
  - Behavior: Open allows joins; close rejects new joins.

- `/hg <arena> autostart <on|off>` — Auto-start when min players reached.
  - Behavior: Starts after configured countdown once min met.

- `/hg <arena> lobby countdown <seconds>` — Set pregame countdown.
  - Behavior: Applies to force or auto starts.

- `/hg <arena> lobby minplayers <value>` — Set minimum players for start.
  - Behavior: Overrides flow default for this arena.

- `/hg <arena> lobby maxplayers <value>` — Set maximum players allowed.
  - Behavior: Caps join capacity.

## Spawn Points

- `/hg <arena> spawn add` — Add a spawn point at your location.
  - Behavior: Appends to spawn list; saved with coordinates and yaw/pitch.

- `/hg <arena> spawn list` — List all spawn points with indices.
  - Behavior: Includes coordinates for verification.

- `/hg <arena> spawn remove <index>` — Remove a spawn point.
  - Behavior: Re-indexes remaining spawns.

- `/hg <arena> spawn clear` — Remove all spawn points.
  - Behavior: Requires confirmation if non-empty.

- `/hg <arena> spawn spread <radius>` — Spread spawns around current center.
  - Behavior: Evenly distributes points on a circle.

- `/hg <arena> spawn sety <y>` — Normalize Y level for all spawns.
  - Behavior: Keeps XZ; updates Y.

## Game Flow

- `/hg <arena> game-flow list` — List flows for this arena.
  - Behavior: Shows name, min/max players, step counts.

- `/hg <arena> game-flow create <flow> <minPlayers> <maxPlayers>` — Create a flow.
  - Behavior: Initializes with no centers/steps.

- `/hg <arena> game-flow delete <flow>` — Delete a flow.
  - Behavior: Denies if currently active/in-use.

- `/hg <arena> game-flow rename <flow> <new-name>` — Rename a flow.
  - Behavior: Updates references.

- `/hg <arena> game-flow copy <flow> <new-name>` — Copy a flow.
  - Behavior: Duplicates centers/steps/settings.

- `/hg <arena> game-flow <flow> minplayers <value>` — Set min players.
- `/hg <arena> game-flow <flow> maxplayers <value>` — Set max players.

- `/hg <arena> game-flow <flow> center list` — List all centers.
- `/hg <arena> game-flow <flow> center add <x> <y> <z>` — Add a center.
- `/hg <arena> game-flow <flow> center remove <index>` — Remove a center.
- `/hg <arena> game-flow <flow> center clear` — Clear all centers.
- `/hg <arena> game-flow <flow> center preview <index>` — Preview a center.
- `/hg <arena> game-flow <flow> center randomize <true|false>` — Toggle random center selection.
- `/hg <arena> game-flow <flow> center choose <index>` — Force choose a center.

- `/hg <arena> game-flow <flow> step list` — List steps in order.
- `/hg <arena> game-flow <flow> step add <radius> <wait> <shrink> <final> <airdrops>` — Add a step.
- `/hg <arena> game-flow <flow> step insert <index> <radius> <wait> <shrink> <final> <airdrops>` — Insert a step.
- `/hg <arena> game-flow <flow> step remove <index>` — Remove a step.
- `/hg <arena> game-flow <flow> step reorder <index> <new-position>` — Reorder a step.

- `/hg <arena> game-flow <flow> step edit <step> radius <value>` — Set border radius for step.
- `/hg <arena> game-flow <flow> step edit <step> wait <value>` — Set wait time before shrink.
- `/hg <arena> game-flow <flow> step edit <step> shrink <value>` — Set shrink duration.
- `/hg <arena> game-flow <flow> step edit <step> final <true|false>` — Mark as final step.
- `/hg <arena> game-flow <flow> step edit <step> airdrops <true|false>` — Enable airdrops for step.
- `/hg <arena> game-flow <flow> step grace <step> <seconds|inherit>` — Override grace period per step (or inherit arena default).

- `/hg <arena> game-flow <flow> validate` — Validate the flow.
  - Behavior: Verifies centers, steps, and constraints.

- `/hg <arena> game-flow <flow> test` — Run a dry-run of the flow.
  - Behavior: Simulates transitions without players.

- `/hg <arena> game-flow <flow> debug dump` — Print detailed flow data.
  - Behavior: For debugging purposes.

## Loot (Chests)

- `/hg <arena> loot tier list` — List loot tiers and weights.
- `/hg <arena> loot tier add <tier-name> <weight>` — Add a loot tier.
- `/hg <arena> loot tier remove <tier-name>` — Remove a loot tier.
- `/hg <arena> loot tier rename <old-name> <new-name>` — Rename a tier.
- `/hg <arena> loot tier weight <tier-name> <weight>` — Set tier weight.
- `/hg <arena> loot tier info <tier-name>` — Show tier items and weight totals.
- `/hg <arena> loot tier clear <tier-name>` — Clear all items in a tier.

- `/hg <arena> loot item add <tier-name> <weight>` — Add held item to tier.
- `/hg <arena> loot item addid <tier-name> <material> <weight>` — Add item by id.
- `/hg <arena> loot item list <tier-name>` — List items with indices.
- `/hg <arena> loot item info <tier-name> <index>` — Show item details.
- `/hg <arena> loot item setweight <tier-name> <index> <weight>` — Adjust weight.
- `/hg <arena> loot item remove <tier-name> <index>` — Remove item.
- `/hg <arena> loot item clear <tier-name>` — Remove all items.

- `/hg <arena> loot profile list` — List chest profiles.
- `/hg <arena> loot profile add <profile-name>` — Create a chest profile.
- `/hg <arena> loot profile remove <profile-name>` — Delete a chest profile.
- `/hg <arena> loot profile rename <old-name> <new-name>` — Rename profile.
- `/hg <arena> loot profile info <profile-name>` — Show profile tiers/rolls.

- `/hg <arena> loot profile tier add <profile-name> <tier-name> <rolls>` — Add tier to profile with rolls.
- `/hg <arena> loot profile tier setrolls <profile-name> <tier-name> <rolls>` — Change rolls for tier.
- `/hg <arena> loot profile tier remove <profile-name> <tier-name>` — Remove tier from profile.
- `/hg <arena> loot profile clear <profile-name>` — Clear all tiers from profile.

- `/hg <arena> loot chest bind <profile-name>` — Bind looked-at chest to profile.
- `/hg <arena> loot chest unbind` — Unbind looked-at chest.
- `/hg <arena> loot chest info` — Show profile bound to looked-at chest.

- `/hg <arena> loot preview <tier-name>` — Preview a single tier’s output.
- `/hg <arena> loot profile preview <profile-name>` — Preview a chest profile’s rolls.

- `/hg <arena> loot validate` — Validate loot configs for this arena.

- `/hg <arena> loot refill` — Refill all bound chests using profiles.
- `/hg <arena> loot chest list` — List all bound chest coordinates.
- `/hg <arena> loot chest clearall` — Unbind all chests for the arena.
- `/hg <arena> loot scan` — Scan world for candidate chests (preview only).

## Airdrops

- `/hg <arena> airdrop tier list` — List airdrop tiers and weights.
- `/hg <arena> airdrop tier add <tier-name> <weight>` — Add an airdrop tier.
- `/hg <arena> airdrop tier remove <tier-name>` — Remove an airdrop tier.
- `/hg <arena> airdrop tier rename <old-name> <new-name>` — Rename a tier.
- `/hg <arena> airdrop tier weight <tier-name> <weight>` — Set tier weight.

- `/hg <arena> airdrop item add <tier-name> <weight>` — Add held item to tier.
- `/hg <arena> airdrop item addid <tier-name> <material> <weight>` — Add item by id.
- `/hg <arena> airdrop item list <tier-name>` — List items with indices.
- `/hg <arena> airdrop item setweight <tier-name> <index> <weight>` — Adjust weight.
- `/hg <arena> airdrop item remove <tier-name> <index>` — Remove item.
- `/hg <arena> airdrop item clear <tier-name>` — Clear all items.

- `/hg <arena> airdrop profile list` — List airdrop profiles.
- `/hg <arena> airdrop profile add <profile-name>` — Create a profile.
- `/hg <arena> airdrop profile remove <profile-name>` — Delete a profile.
- `/hg <arena> airdrop profile rename <old-name> <new-name>` — Rename profile.
- `/hg <arena> airdrop profile info <profile-name>` — Show profile tiers/rolls.

- `/hg <arena> airdrop profile tier add <profile-name> <tier-name> <rolls>` — Add tier with rolls.
- `/hg <arena> airdrop profile tier setrolls <profile-name> <tier-name> <rolls>` — Change rolls.
- `/hg <arena> airdrop profile tier remove <profile-name> <tier-name>` — Remove tier.
- `/hg <arena> airdrop profile clear <profile-name>` — Clear all tiers.

- `/hg <arena> airdrop loc add <profile-name>` — Add an airdrop location with profile.
- `/hg <arena> airdrop loc remove <index>` — Remove an airdrop location.
- `/hg <arena> airdrop loc list` — List all airdrop locations.
- `/hg <arena> airdrop loc clear` — Clear all airdrop locations.

- `/hg <arena> airdrop spawn <index>` — Trigger an airdrop at a saved location.
- `/hg <arena> airdrop spawnhere <profile-name>` — Trigger an airdrop at your location.

- `/hg <arena> airdrop preview <profile-name>` — Preview an airdrop’s contents.
- `/hg <arena> airdrop validate` — Validate airdrop configs for this arena.

- `/hg <arena> airdrop interval <seconds>` — Schedule recurring airdrops.
- `/hg <arena> airdrop setheight <y>` — Set crate drop height.
- `/hg <arena> airdrop speed <value>` — Set descent speed.
- `/hg <arena> airdrop enable` — Enable airdrops for the match.
- `/hg <arena> airdrop disable` — Disable airdrops for the match.
- `/hg <arena> airdrop hologram <on|off>` — Toggle hologram markers.

## Runtime Operations

- `/hg pause <arena>` — Pause timers/shrink and action systems.
- `/hg resume <arena>` — Resume a paused match.
- `/hg broadcast <arena> <message>` — Send an arena-scoped broadcast.
- `/hg title <arena> <message>` — Send a title to all arena players.

## HUD and UX

- `/hg <arena> hud scoreboard <on|off>` — Toggle scoreboard.
- `/hg <arena> hud bossbar <on|off>` — Toggle bossbar.
- `/hg <arena> hud actionbar <on|off>` — Toggle actionbar updates.

## Configuration Toggles

- `/hg <arena> config set <key> <value>` — Generic config setter.
- `/hg <arena> pvp <on|off>` — Toggle PvP (e.g., for grace/lobby).
- `/hg <arena> friendlyfire <on|off>` — Toggle team damage.
- `/hg <arena> grace <seconds>` — Set grace period duration.
- `/hg <arena> natural-regen <on|off>` — Toggle vanilla health regeneration.
- `/hg <arena> keep-inventory <on|off>` — Toggle keep inventory on death.
- `/hg <arena> fall-damage <on|off>` — Toggle fall damage.
- `/hg <arena> hunger <on|off>` — Toggle hunger mechanic.
- `/hg <arena> config blockwhitelist add|remove|list|clear <material>` — Allow select blocks to be edited even when block breaking is disabled.
- `/hg <arena> config blockblacklist add|remove|list|clear <material>` — Deny editing specific blocks even when block breaking is enabled.
- `/hg <arena> config advanced spectate pickup|interact <on|off>` — Fine-tune what spectators can pick up or interact with.
- `/hg <arena> config advanced blocks whitelist|blacklist ...` — Same as the base commands, grouped under the advanced namespace.
- `/hg <arena> config advanced validate` — Summarize advanced rule issues (e.g., empty whitelist/blacklist combos).

## Stats Administration

- `/hg resetstats <player|all>` — Reset stored stats.
- `/hg stats set <player> <key> <value>` — Override a stat value.
- `/hg elo <player>` — Show or recompute player ELO.

## Teams (Optional Module)

- `/hg team create <name>` — Create a party.
- `/hg team disband` — Disband your team.
- `/hg team invite <player>` — Invite a player.
- `/hg team kick <player>` — Remove a member.
- `/hg team join <player>` — Accept an invitation.
- `/hg team leave` — Leave current team.

## Maintenance and Utilities

- `/hg <arena> cleanup` — Clear dropped items/mobs/projectiles in arena world.
- `/hg reload` — Reload configs/messages safely.
- `/hg save` — Persist arenas/config/state to disk.
- `/hg debug <on|off>` — Toggle verbose logging and debug overlays.
