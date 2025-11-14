package dev.patric.battleroyale.integrations.papi;

import dev.patric.battleroyale.BattleRoyalePlugin;
import dev.patric.battleroyale.core.Arena;
import dev.patric.battleroyale.core.ArenaRegistry;
import dev.patric.battleroyale.core.MatchService;
import dev.patric.battleroyale.core.StatsService;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.UUID;

public class BRPlaceholderExpansion extends PlaceholderExpansion {
    private final BattleRoyalePlugin plugin;
    private final ArenaRegistry registry;
    private final MatchService match;
    private final StatsService stats;

    public BRPlaceholderExpansion(BattleRoyalePlugin plugin, ArenaRegistry registry, MatchService match, StatsService stats) {
        this.plugin = plugin;
        this.registry = registry;
        this.match = match;
        this.stats = stats;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "br"; // usage: %br_...%
    }

    @Override
    public @NotNull String getAuthor() {
        return String.join(", ", plugin.getDescription().getAuthors());
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() { return true; }

    @Override
    public boolean canRegister() { return true; }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        try {
            params = params.toLowerCase(Locale.ROOT);

            // Player stats: br_player_wins, br_player_kills, ...
            if (params.startsWith("player_")) {
                if (player == null || player.getUniqueId() == null) return "0";
                var rec = stats.get(player.getUniqueId());
                switch (params) {
                    case "player_wins": return Integer.toString(rec.wins);
                    case "player_kills": return Integer.toString(rec.kills);
                    case "player_deaths": return Integer.toString(rec.deaths);
                    case "player_elo": return Integer.toString(rec.elo);
                    case "player_playtime": return Integer.toString(rec.playtimeSeconds);
                }
            }

            // Leaderboards: br_top_wins_1..10 → "name: value"
            if (params.startsWith("top_")) {
                String[] parts = params.split("_");
                if (parts.length == 3) {
                    String metric = parts[1];
                    int idx;
                    try { idx = Integer.parseInt(parts[2]); } catch (Exception e) { idx = 1; }
                    idx = Math.max(1, Math.min(50, idx));
                    var list = stats.top(metric, idx);
                    if (list.isEmpty()) return "";
                    return list.get(idx - 1);
                }
            }

            // Arena info: br_arena_<name>_status|players|spectators|phase|countdown
            if (params.startsWith("arena_")) {
                String[] parts = params.split("_");
                if (parts.length >= 3) {
                    String arenaName = parts[1];
                    String key = parts[2];
                    var arena = registry.get(arenaName).orElse(null);
                    if (arena == null) return "";
                    var m = match.getMatch(arena);
                    switch (key) {
                        case "status":
                            switch (m.state) {
                                case IDLE: return "idle";
                                case LOBBY_COUNTDOWN: return "countdown";
                                case RUNNING: return "running";
                            }
                        case "players": return Integer.toString(arena.getPlayers().size());
                        case "spectators": return Integer.toString(arena.getSpectators().size());
                        case "phase": return Integer.toString(m.currentStepIndex + 1);
                        case "countdown": return Integer.toString(Math.max(0, m.lobbyRemaining));
                    }
                }
            }

            // Contextual (by player arena): br_step, br_border_radius, br_next_drop_eta, br_alive, br_queue_open
            if (player != null) {
                var arena = findArenaByPlayer(player.getUniqueId());
                if (arena != null) {
                    var m = match.getMatch(arena);
                    switch (params) {
                        case "step": return Integer.toString(m.currentStepIndex + 1);
                        case "border_radius":
                            int idx = Math.max(0, Math.min(arena.getFlow().getSteps().size()-1, m.currentStepIndex));
                            double r = arena.getFlow().getSteps().get(idx).radius;
                            return Integer.toString((int)Math.round(r));
                        case "next_drop_eta": return Integer.toString(Math.max(0, secondsUntil(m.nextAirdropAt)));
                        case "alive": return Integer.toString(m.alive.size());
                        case "queue_open": return Boolean.toString(arena.isEnabled() && !arena.isLocked());
                    }
                }
            }

        } catch (Throwable t) {
            Bukkit.getLogger().warning("[BattleRoyale] PAPI error: " + t.getMessage());
        }
        return null;
    }

    private int secondsUntil(long when) {
        if (when <= 0) return -1;
        long diff = when - System.currentTimeMillis();
        return (int) Math.max(0, diff / 1000L);
    }

    private Arena findArenaByPlayer(UUID uuid) {
        for (Arena a : registry.all()) {
            if (a.getPlayers().contains(uuid) || a.getSpectators().contains(uuid)) return a;
        }
        return null;
    }
}
