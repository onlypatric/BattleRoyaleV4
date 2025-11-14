package dev.patric.battleroyale.core;

import dev.patric.battleroyale.BattleRoyalePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.WorldBorder;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.entity.Player;

import java.util.*;

public class MatchService {
    public enum State { IDLE, LOBBY_COUNTDOWN, RUNNING }

    public static class Match {
        public State state = State.IDLE;
        public int lobbyTaskId = -1;
        public int lobbyRemaining = 0;
        public final List<Integer> tasks = new ArrayList<>();
        public long graceEndsAt = 0L;
        public int currentStepIndex = 0;
        public final Set<UUID> alive = new HashSet<>();
        public boolean paused = false;
        public long nextAirdropAt = -1L;
        public int hudTaskId = -1;
    }

    private final BattleRoyalePlugin plugin;
    private final ArenaRegistry registry;
    private final ScoreboardService scoreboard;
    private final StatsService stats;
    private final Map<String, Match> matches = new HashMap<>();
    private dev.patric.battleroyale.core.TeamService teams;

    public MatchService(BattleRoyalePlugin plugin, ArenaRegistry registry, ScoreboardService scoreboard, StatsService stats) {
        this.plugin = plugin;
        this.registry = registry;
        this.scoreboard = scoreboard;
        this.stats = stats;
    }

    public void setTeams(dev.patric.battleroyale.core.TeamService teams) { this.teams = teams; }

    public Match getMatch(Arena arena) { return matches.computeIfAbsent(arena.getName(), k -> new Match()); }

    public boolean start(Arena arena, boolean force) {
        var match = getMatch(arena);
        if (match.state != State.IDLE) return false;
        if (arena.getPlayers().size() < arena.getMinPlayers() && !force) {
            broadcast(arena, Component.text("Not enough players to start.", NamedTextColor.RED));
            return false;
        }

        // Ensure flow default if missing
        ensureDefaultFlow(arena);

        match.state = State.LOBBY_COUNTDOWN;
        match.paused = false;
        match.lobbyRemaining = arena.getLobbyCountdownSeconds();
        match.lobbyTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () -> {
            if (match.paused) return;
            if (match.lobbyRemaining <= 0) {
                Bukkit.getScheduler().cancelTask(match.lobbyTaskId);
                match.lobbyTaskId = -1;
                beginGame(arena, match);
                return;
            }
            actionbar(arena, Component.text("Starting in "+match.lobbyRemaining+"s", NamedTextColor.YELLOW));
            for (UUID id : arena.getPlayers()) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) {
                    if (arena.isHudScoreboard()) {
                        scoreboard.attach(p);
                        scoreboard.updateLobby(p, match.lobbyRemaining, arena.getPlayers().size(), arena.getMinPlayers(), !arena.isLocked(), arena.isHudBossbar(), arena.isTeamsAllowed());
                    }
                }
            }
            match.lobbyRemaining--;
        }, 0L, 20L);
        return true;
    }

    public void maybeAutostart(Arena arena) {
        var match = getMatch(arena);
        if (!arena.isAutostart()) return;
        if (match.state != State.IDLE) return;
        if (arena.getPlayers().size() >= arena.getMinPlayers()) {
            start(arena, false);
        }
    }

    private void beginGame(Arena arena, Match match) {
        match.state = State.RUNNING;
        match.alive.clear();
        match.alive.addAll(arena.getPlayers());
        match.currentStepIndex = 0;
        match.paused = false;

        // Clear lobby/spectator hotbar items from players
        for (java.util.UUID id : arena.getPlayers()) { var pl=org.bukkit.Bukkit.getPlayer(id); if (pl!=null) dev.patric.battleroyale.ui.HotbarGui.clear(pl); }

        // Teleport players to spawns (team-aware)
        var spawns = arena.getSpawns();
        if (!spawns.isEmpty()) {
            if (teams != null) {
                // Group by team; players without a team are solo groups
                java.util.Map<String, java.util.List<UUID>> groups = new java.util.LinkedHashMap<>();
                for (UUID id : arena.getPlayers()) {
                    var ot = teams.ofPlayer(id);
                    String key = ot.map(t -> t.name.toLowerCase(java.util.Locale.ROOT)).orElse("solo:"+id);
                    groups.computeIfAbsent(key, k -> new java.util.ArrayList<>()).add(id);
                }
                int si = 0;
                for (var entry : groups.values()) {
                    var base = spawns.get(si % spawns.size()); si++;
                    for (UUID id : entry) { var p = Bukkit.getPlayer(id); if (p!=null && p.isOnline()) p.teleport(base); }
                }
            } else {
                int i = 0;
                for (UUID id : arena.getPlayers()) {
                    Player p = Bukkit.getPlayer(id);
                    if (p != null && p.isOnline()) { p.teleport(spawns.get(i % spawns.size())); i++; }
                }
            }
        }

        // Choose center if randomize is on
        var world = arena.world().orElse(null);
        if (world != null) {
            if (arena.getFlow().isCenterRandomize() && !arena.getFlow().getCenters().isEmpty()) {
                var cands = arena.getFlow().getCenters();
                org.bukkit.Location chosen = cands.get(new java.util.Random().nextInt(cands.size()));
                arena.getFlow().setCenter(chosen);
            }
            WorldBorder border = world.getWorldBorder();
            var center = arena.getFlow().getCenter();
            border.setCenter(center.getX(), center.getZ());
            double startSize = arena.getFlow().getSteps().get(0).radius * 2.0;
            border.setSize(Math.max(1.0, startSize));
        }

        applyGraceOverride(arena, match, true);
        // Schedule steps
        scheduleNextStep(arena, match);
        // Schedule airdrops
        scheduleAirdrops(arena, match);
        // HUD update task (every second)
        match.hudTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () -> updateHud(arena, match), 20L, 20L);
    }

    private void scheduleNextStep(Arena arena, Match match) {
        var steps = arena.getFlow().getSteps();
        int idx = match.currentStepIndex;
        if (idx >= steps.size()-1) return; // final step reached
        var thisStep = steps.get(idx);
        var nextStep = steps.get(idx+1);

        // Wait then shrink to next
        int waitTicks = Math.max(0, thisStep.waitSeconds) * 20;
        int taskId = Bukkit.getScheduler().scheduleSyncDelayedTask(plugin, () -> {
            if (match.paused) { scheduleNextStep(arena, match); return; }
            var world = arena.world().orElse(null);
            if (world != null) {
                WorldBorder border = world.getWorldBorder();
                double targetSize = Math.max(1.0, nextStep.radius * 2.0);
                border.setSize(targetSize, Math.max(0, nextStep.shrinkSeconds));
            }
            match.currentStepIndex++;
            applyGraceOverride(arena, match, true);
            actionbar(arena, Component.text("Border shrinking...", NamedTextColor.RED));
            if (!nextStep.isFinal) {
                scheduleNextStep(arena, match);
            }
        }, waitTicks);
        match.tasks.add(taskId);
    }

    private void scheduleAirdrops(Arena arena, Match match) {
        var ad = arena.getAirdrop();
        if (!ad.enabled || ad.intervalSeconds <= 0 || ad.locations.isEmpty()) return;
        int ticks = Math.max(20, ad.intervalSeconds * 20);
        int taskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () -> {
            if (match.paused) return;
            // choose a random location
            int idx = new java.util.Random().nextInt(ad.locations.size());
            var loc = ad.locations.get(idx);
            spawnAirdropAt(arena, loc.loc, loc.profile);
            match.nextAirdropAt = System.currentTimeMillis() + (long) ad.intervalSeconds * 1000L;
        }, ticks, ticks);
        match.tasks.add(taskId);
        match.nextAirdropAt = System.currentTimeMillis() + (long) ad.intervalSeconds * 1000L;
    }

    private java.util.List<ItemStack> generateAirdropItems(Arena arena, String profileName) {
        var profile = arena.getAirdrop().profiles.get(profileName);
        if (profile == null) return java.util.List.of();
        java.util.Random rnd = new java.util.Random();
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        for (var e : profile.tiers.entrySet()) {
            String tierName = e.getKey();
            int rolls = e.getValue();
            var tier = arena.getAirdrop().tiers.get(tierName);
            if (tier == null) continue;
            for (int i=0;i<rolls;i++) {
                var li = tier.roll(rnd);
                if (li != null) out.add(new ItemStack(li.material, 1));
            }
        }
        return out;
    }

    private void spawnAirdropAt(Arena arena, org.bukkit.Location base, String profile) {
        var world = arena.world().orElse(null);
        if (world == null) return;
        var loc = clampToBorder(world.getWorldBorder(), base).clone();
        loc = findSafeDropLocation(world, loc, 8, 16);
        Block block = world.getBlockAt(loc);
        block.setType(Material.CHEST, false);
        if (block.getState() instanceof Container c) {
            Inventory inv = c.getInventory();
            inv.clear();
            var items = generateAirdropItems(arena, profile);
            java.util.List<Integer> slots = new java.util.ArrayList<>();
            for (int si=0; si<inv.getSize(); si++) slots.add(si);
            java.util.Collections.shuffle(slots, new java.util.Random());
            int i = 0;
            for (ItemStack it : items) { if (i >= slots.size()) break; inv.setItem(slots.get(i++), it); }
            // Optional hologram marker using an invisible armor stand
            if (arena.getAirdrop().hologram) {
                var as = world.spawn(loc.clone().add(0.5, 1.2, 0.5), org.bukkit.entity.ArmorStand.class, stand -> {
                    stand.setVisible(false);
                    stand.setMarker(true);
                    stand.setGravity(false);
                    stand.customName(Component.text("Airdrop"));
                    stand.setCustomNameVisible(true);
                });
                // remove in 5 minutes
                Bukkit.getScheduler().runTaskLater(plugin, as::remove, 20L * 300);
            }
        }
    }

    private org.bukkit.Location clampToBorder(WorldBorder border, org.bukkit.Location loc) {
        if (border == null) return loc;
        var center = border.getCenter();
        double radius = border.getSize() / 2.0 - 1.0; // small padding
        double dx = loc.getX() - center.getX();
        double dz = loc.getZ() - center.getZ();
        double dist = Math.sqrt(dx*dx + dz*dz);
        if (dist <= radius) return loc;
        double scale = radius / Math.max(1e-6, dist);
        return new org.bukkit.Location(loc.getWorld(), center.getX() + dx * scale, loc.getY(), center.getZ() + dz * scale, loc.getYaw(), loc.getPitch());
    }

    private org.bukkit.Location findSafeDropLocation(org.bukkit.World world, org.bukkit.Location base, int searchRadius, int maxTries) {
        // Start at clamped base and try offsets in a spiral to avoid liquids/unsafe blocks
        java.util.Random rnd = new java.util.Random();
        int tries = 0;
        org.bukkit.Location best = base.clone();
        while (tries++ < maxTries) {
            double angle = rnd.nextDouble() * Math.PI * 2;
            int r = rnd.nextInt(Math.max(1, searchRadius));
            int x = base.getBlockX() + (int) Math.round(Math.cos(angle) * r);
            int z = base.getBlockZ() + (int) Math.round(Math.sin(angle) * r);
            int y = world.getHighestBlockYAt(x, z);
            org.bukkit.Location loc = new org.bukkit.Location(world, x + 0.5, y, z + 0.5, base.getYaw(), base.getPitch());
            if (isSafeGround(world.getBlockAt(x, y - 1, z).getType()) && world.getBlockAt(x, y, z).isEmpty()) {
                return loc;
            }
            best = loc;
        }
        return best;
    }

    private boolean isSafeGround(Material m) {
        if (m == Material.LAVA || m == Material.WATER) return false;
        String name = m.name();
        if (name.contains("LEAVES") || name.contains("LOG") || name.contains("SAPLING")) return false;
        return m.isSolid();
    }

    private void ensureDefaultFlow(Arena arena) {
        var world = arena.world().orElse(null);
        if (world == null) return;
        var flow = arena.getFlow();
        if (flow.getCenter() == null) flow.setCenter(world.getSpawnLocation());
        if (flow.getSteps().isEmpty()) {
            // radius in blocks; simple 4-step flow
            flow.getSteps().add(new GameFlow.Step(200, 30, 30, false));
            flow.getSteps().add(new GameFlow.Step(120, 45, 30, false));
            flow.getSteps().add(new GameFlow.Step(60, 60, 30, false));
            flow.getSteps().add(new GameFlow.Step(20, 60, 0, true));
        }
    }

    public void stop(Arena arena) {
        var match = getMatch(arena);
        if (match.lobbyTaskId != -1) Bukkit.getScheduler().cancelTask(match.lobbyTaskId);
        for (int id : match.tasks) Bukkit.getScheduler().cancelTask(id);
        match.tasks.clear();
        match.state = State.IDLE;
        match.alive.clear();
        match.graceEndsAt = 0L;

        var world = arena.world().orElse(null);
        if (world != null) {
            // Reset border to a large size (server default-ish)
            WorldBorder border = world.getWorldBorder();
            border.setSize(5_999_968D);
        }

        // Teleport participants to end if set
        for (UUID id : new HashSet<>(arena.getPlayers())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline() && arena.getEnd() != null) p.teleport(arena.getEnd());
            if (p != null) scoreboard.detach(p);
        }
        // Accumulate playtime for remaining alive
        long now2 = System.currentTimeMillis();
        for (UUID id : new HashSet<>(match.alive)) {
            // if they had a start time
            // no map stored here; skip if not tracked
        }
        // Disable spectator flight for any remaining spectators and restore visibility
        for (UUID id : new HashSet<>(arena.getSpectators())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) { dev.patric.battleroyale.util.Visibility.showSpectatorToPlayers(plugin, arena, p); p.setAllowFlight(false); p.setFlying(false); if (arena.getEnd() != null) p.teleport(arena.getEnd()); scoreboard.detach(p); dev.patric.battleroyale.ui.HotbarGui.clear(p); }
        }
        // Clear participants (v1 simple cleanup)
        arena.getPlayers().clear();
        arena.getSpectators().clear();
        broadcast(arena, Component.text("Match stopped.", NamedTextColor.YELLOW));
    }

    public void onEliminated(Arena arena, UUID playerId) {
        var match = getMatch(arena);
        match.alive.remove(playerId);
        checkWin(arena);
    }

    public void checkWin(Arena arena) {
        var match = getMatch(arena);
        if (match.state != State.RUNNING) return;
        for (UUID id : arena.getPlayers()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && arena.isHudScoreboard()) scoreboard.updateRunning(p, match.alive.size(), match.currentStepIndex, computeNextDropSeconds(match), arena.isHudBossbar(), arena.isTeamsAllowed());
        }
        // Determine winner: player or team
        if (match.alive.isEmpty()) {
            broadcast(arena, Component.text("No winner (all eliminated)", NamedTextColor.GOLD));
            stop(arena); return;
        }
        // If teams is configured and all alive belong to the same team, team win
        if (teams != null && match.alive.size() >= 1) {
            java.util.Set<String> aliveTeams = new java.util.HashSet<>();
            UUID sample = null;
            for (UUID id : match.alive) {
                var ot = teams.ofPlayer(id);
                aliveTeams.add(ot.map(t -> t.name.toLowerCase(java.util.Locale.ROOT)).orElse("solo:"+id));
                sample = id;
            }
            if (aliveTeams.size() == 1) {
                // Team (or solo) win
                var ot = teams.ofPlayer(sample);
                if (ot.isPresent()) {
                    var t = ot.get();
                    broadcast(arena, Component.text("Team "+t.name+" wins!", NamedTextColor.GOLD));
                    if (stats != null) {
                        for (UUID id : t.members) if (arena.getPlayers().contains(id)) stats.incrementWin(id);
                    }
                } else {
                    // Solo win
                    Player p = Bukkit.getPlayer(sample);
                    if (p != null) {
                        broadcast(arena, Component.text(p.getName()+" wins!", NamedTextColor.GOLD));
                        if (stats != null) stats.incrementWin(sample);
                    }
                }
                stop(arena); return;
            }
        }
        // Fallback: single player alive wins
        if (match.alive.size() == 1) {
            UUID winner = match.alive.iterator().next();
            Player p = Bukkit.getPlayer(winner);
            if (p != null) {
                broadcast(arena, Component.text(p.getName()+" wins!", NamedTextColor.GOLD));
                if (stats != null) stats.incrementWin(winner);
            }
            stop(arena);
        }
    }

    public boolean isGraceActive(Arena arena) {
        var m = getMatch(arena);
        return m.state == State.RUNNING && System.currentTimeMillis() < m.graceEndsAt;
    }

    private void broadcast(Arena arena, Component msg) {
        for (UUID id : arena.getPlayers()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) p.sendMessage(msg);
        }
    }

    private void actionbar(Arena arena, Component msg) {
        if (!arena.isHudActionbar()) return;
        for (UUID id : arena.getPlayers()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline() && scoreboard.isActionbarEnabled(p.getUniqueId())) p.sendActionBar(msg);
        }
    }

    public void pause(Arena arena) { var m=getMatch(arena); m.paused = true; actionbar(arena, Component.text("Paused", NamedTextColor.GRAY)); }
    public void resume(Arena arena) { var m=getMatch(arena); m.paused = false; actionbar(arena, Component.text("Resumed", NamedTextColor.GRAY)); }
    public void skipStep(Arena arena) {
        var m = getMatch(arena);
        var steps = arena.getFlow().getSteps();
        if (m.currentStepIndex < steps.size()-1) {
            m.currentStepIndex++;
            var world = arena.world().orElse(null);
            if (world != null) {
                WorldBorder border = world.getWorldBorder();
                double size = Math.max(1.0, steps.get(m.currentStepIndex).radius * 2.0);
                border.setSize(size);
            }
            applyGraceOverride(arena, m, true);
        }
    }

    private void applyGraceOverride(Arena arena, Match match, boolean announce) {
        int seconds = arena.getGraceSeconds();
        var steps = arena.getFlow().getSteps();
        if (!steps.isEmpty()) {
            int idx = Math.min(match.currentStepIndex, steps.size()-1);
            var step = steps.get(idx);
            if (step.graceSeconds != null) seconds = step.graceSeconds;
        }
        if (seconds <= 0) {
            match.graceEndsAt = 0L;
            return;
        }
        match.graceEndsAt = System.currentTimeMillis() + (long) seconds * 1000L;
        if (announce) broadcast(arena, Component.text("Grace period: " + seconds + "s", NamedTextColor.GRAY));
    }

    private void updateHud(Arena arena, Match match) {
        for (UUID id : arena.getPlayers()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && arena.isHudScoreboard()) scoreboard.updateRunning(p, match.alive.size(), match.currentStepIndex, computeNextDropSeconds(match), arena.isHudBossbar(), arena.isTeamsAllowed());
        }
    }

    private int computeNextDropSeconds(Match m) {
        if (m.nextAirdropAt <= 0) return -1;
        long diff = m.nextAirdropAt - System.currentTimeMillis();
        return (int) Math.max(0, diff / 1000L);
    }

    public void onPlayerJoin(Arena arena) {
        var m = getMatch(arena);
        if (m.state == State.IDLE) {
            if (arena.isAutostart() && arena.getPlayers().size() >= arena.getMinPlayers()) start(arena, false);
        } else if (m.state == State.LOBBY_COUNTDOWN) {
            m.lobbyRemaining = arena.getLobbyCountdownSeconds();
        }
    }

    public void detachHud(UUID playerId) {
        Player p = Bukkit.getPlayer(playerId);
        if (p != null) {
            scoreboard.detach(p);
        }
    }
}
