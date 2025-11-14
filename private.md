Here’s a solid “next” plan to wrap v2 and tee up v3. Pick what you want me to tackle first.

Polish v2

HUD polish: add bossbar + richer scoreboard lines (alive, radius, next airdrop timer).
Airdrops+: ensure spawn inside current border; optional falling-crate animation; optional holograms (via softdepend).
Commands QoL: add aliases (“br”, “hungergames”), /hg who <arena>, /hg status all, queue open/close.
Runtime control: /hg pause, /hg resume, /hg skipstep for testing.
Stats UI: /hg stats <player> detail view; async DB writes; track playtime.
Foundation

Messages/localization: externalize messages (MiniMessage), simple placeholders, per‑locale files.
Permissions matrix: document and standardize perms per command.
Autosave + backups: periodic YAML save and a simple backup rotation.
Performance/Compat

Async for chest refill/scan and file IO paths; basic caches.
Optionally add Folia‑safe scheduler abstraction.
Docs/Release

Update ROADMAP ticks; expand commands.md with the new loot/airdrop sections.
Add README (setup, quickstart, permissions) and a minimal CI build.
Quick wins I can do next (you choose)

Add bossbar + enhanced scoreboard and /hg who, /hg status all.
Implement pause/resume/skipstep and queue open/close.
Add aliases (“br”, “hungergames”) and /hg stats <player> detail.