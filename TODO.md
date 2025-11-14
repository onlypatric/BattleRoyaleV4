# TODO / Work Tracking

## Immediate Follow-ups

- [ ] **Arena management UX** — Ship improvements in four bite-sized phases:
 1. **Scoped builder + selection**
   - [x] Implement `selectedArena` map keyed by sender (UUID or console id) inside `CommandRegistrar`.
   - [x] Add `/hg arena select <name>` (with validation + auto-select after `/hg arena create`) and `/hg arena context` commands.
   - [x] Provide helper methods `getSelectedArena`, `setSelectedArena`, and `requireSelection` to reuse within commands.
   - [x] Update the `scoped` builder to make the `arena` argument optional, and create `requireArena(ctx)` that falls back to the selection.
   - [x] Wire all admin subcommands under `scoped` to call the new helper instead of directly dereferencing `ctx.get("arena")`.
   - [x] Update tab completion (suggestions provider) to reflect the currently selected arena (e.g., return it as first option).
   - [x] Add localized messages (`arena_select_set/context/required`) and a README/commands note about the new workflow.
2. **Create/info/list polish** — Make `/hg arena create <name>` reject dupes unless `--force`, auto-select the created arena, and emit status summaries via a shared `showArenaSummary` helper. Extend `/hg arena list` to show enabled/locked/world info plus the current selection marker.
   - [x] Add optional `--force` flag to `/hg arena create`, reject duplicates otherwise, and show the summary after creation.
   - [x] Auto-select newly created arenas.
   - [x] Implement `showArenaSummary` + selection marker and use it in `/hg arena list`.
  3. [x] **Destructive actions** — Wrap `/hg arena delete <name>` and `/hg arena rename/clone` behind a confirmation flow: first command posts a token, second `/hg arena confirm <token>` executes. Persist arenas after rename/clone, update YAML files, and clear selection when deleting the active arena.
  4. [ ] **Contextual warnings + messages** — Add localized prompts for missing selection, destructive confirmations, and success/error states (`messages.yml`). Update README/commands docs to mention the new selection workflow and confirmation steps.
  _Owner hint: once phase 1 is in, the remaining admin commands can reuse the shared selection helper._

- [ ] **Message externalisation audit** — There are still hard-coded strings (e.g., loot/airdrop responses in `CommandRegistrar.java` and portions of `MatchService.java`). Extract them to `messages.yml`, wire through `MessageService`, and add `/hg reloadmessages` coverage for the new keys.

- [ ] **`/hg help` tree and permissions doc** — Expand `sendHelp`/`sendTeamHelp` into a dynamic help tree (player/admin/teams/advanced sections).

## Medium-Term Improvements

- [ ] **Folia-safe match scheduling** — Autosave/backups already use a Folia-aware scheduler, but match timers/HUD ticks still run on Bukkit schedulers (`MatchService.java`). Switch to the Folia GlobalRegionScheduler helper to avoid region thread violations and document the fallback path.

- [ ] **Structured logging + `/hg debug`** — Add a debug flag (per-arena or global) that emits structured events (step transitions, loot refills, spectator actions) to the console. Expose it via `/hg debug <on|off>` and include per-arena overrides for noisy arenas.

- [ ] **Teams module polish** — Finish the roadmap items left after localisation:  
  - Team invites from offline players (store invites + deliver message on join).  
  - `/hg team info` to show current roster and friendly-fire status.  
  - Optional “teams disabled” messaging in `/hg help team` when an arena forbids teams.

- [ ] **Hotbar GUI extensibility** — Spectator/lobby hotbars are hard-coded (`HotbarGui.java`). Add config or API hooks so server owners can swap actions or insert custom shortcuts, and persist user HUD preferences.

- [ ] **Tests for new features** — Extend `TeamServiceTest` coverage to block list parsing, grace overrides, and advanced config serialization/deserialization (unit tests for `PersistenceService` and `MatchService.applyGraceOverride`).
- [ ] **Admin GUI configuration** — Build a YAML-defined admin GUI so server owners can curate menus (compass-based selector, quick config toggles). Use the following blueprint as the implementation spec:

  1. **File layout**  
     - Create `config/admin-gui.yml`.  
     - Top-level sections: `menus`, `items`, `actions`, `conditions`.

  2. **Menu metadata** (`menus`)  
     - Each menu has an id (`arena_dashboard`, `flow_editor`, etc.), title, rows, fill item, and slot mapping.  
     - Example:
       ```yaml
       menus:
         arena_dashboard:
           title: "<gold>Arena Dashboard</gold>"
           rows: 3
           fill: filler_dark
           slots:
             10: arena_enable_toggle
             11: arena_lock_toggle
             12: arena_queue_toggle
             14: open_flow_menu
             16: open_loot_menu
       ```

  3. **Item templates** (`items`)  
     - Define reusable item descriptions (material, name, lore, flags, glowing).  
     - Support placeholders for arena data (e.g., `<arena_name>`, `<enabled_state>`).  
     - Example:
       ```yaml
       items:
         arena_enable_toggle:
           material: REDSTONE_TORCH
           name: "<yellow>Toggle Arena</yellow>"
           lore:
             - "<gray>Current:</gray> <state_enabled>"
           flags: [HIDE_ATTRIBUTES]
       ```

  4. **Actions** (`actions`)  
     - Map item ids to command sequences or built-in behaviors.  
     - Types: `command` (executes `/hg ...`), `submenu` (open another menu), `callback` (custom Java handler).  
     - Example:
       ```yaml
       actions:
         arena_enable_toggle:
           type: command
           value: "hg <arena> enable"
           confirm: true
         open_flow_menu:
           type: submenu
           value: flow_editor
       ```

  5. **Conditions** (`conditions`)  
     - Optional gating expressions (`requires_permission`, `arena_state`, `teams_allowed`).  
     - Menus/items check conditions before rendering or executing actions; hide or replace with disabled variant.

  6. **Event flow**  
     - `/hg admin gui` opens `arena_dashboard`, injecting selected arena context.  
     - Clicks run through condition → action pipeline; after completion, menu refreshes to reflect new state.  
     - Provide API hook so other plugins can register custom actions.

  7. **Extensibility**  
     - Allow additional menus via datapack-like folders (`config/admin-gui.d/*.yml`).  
     - Document placeholders, available conditions, and action types in README.

## Long-Term / Release Prep

- [ ] **Arena world reset / template support** — Earlier planning mentioned world template resets. Decide whether to reintroduce the feature or document that external tools should be used (currently removed per user request).

- [ ] **PlaceholderAPI / API surface** — Finish the placeholder expansion (see `integrations/papi/BRPlaceholderExpansion.java`) and document every placeholder in `README.md` along with usage examples for scoreboards/scoreboard plugins.

- [ ] **bStats + release workflow** — Wire optional bStats metrics (with a toggle in `config.yml`), and capture a release checklist (build, changelog, config diff) since GitHub Actions were removed from scope.

- [ ] **Interactive docs & onboarding** — Generate Markdown docs (maybe from `commands.md`) so server admins have a polished reference. Integrate them with the in-game `/hg help` tree for consistency.

- [ ] **Performance tuning guide** — Provide recommendations for 50–100 player matches: scheduler interval knobs, loot refill batch sizes (`LootService`), and tips for running on Folia or multi-arena setups.
