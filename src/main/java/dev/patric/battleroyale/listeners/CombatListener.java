package dev.patric.battleroyale.listeners;

import dev.patric.battleroyale.BattleRoyalePlugin;
import dev.patric.battleroyale.core.Arena;
import dev.patric.battleroyale.core.ArenaRegistry;
import dev.patric.battleroyale.core.MatchService;
import dev.patric.battleroyale.core.StatsService;
import dev.patric.battleroyale.i18n.MessageService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Optional;
import java.util.UUID;

public class CombatListener implements Listener {
    private final ArenaRegistry registry;
    private final MatchService matchService;
    private final BattleRoyalePlugin plugin;
    private final StatsService stats;
    private final dev.patric.battleroyale.core.TeamService teams;
    private final MessageService msg;

    public CombatListener(ArenaRegistry registry, MatchService matchService, BattleRoyalePlugin plugin, StatsService stats, dev.patric.battleroyale.core.TeamService teams, MessageService msg) {
        this.registry = registry;
        this.matchService = matchService;
        this.plugin = plugin;
        this.stats = stats;
        this.teams = teams;
        this.msg = msg;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPvP(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;
        Player attacker = null;
        if (e.getDamager() instanceof Player p) attacker = p;
        else if (e.getDamager() instanceof org.bukkit.entity.Projectile proj && proj.getShooter() instanceof Player p) attacker = p;
        if (attacker == null) return;

        Optional<Arena> arenaOpt = registry.findByWorld(victim.getWorld());
        if (arenaOpt.isEmpty()) return;
        Arena arena = arenaOpt.get();
        if (!arena.getPlayers().contains(victim.getUniqueId()) || !arena.getPlayers().contains(attacker.getUniqueId())) return;

        if (!arena.isPvpEnabled()) {
            e.setCancelled(true);
            msg.send(attacker, "pvp_disabled");
            return;
        }

        // Grace period prohibition
        if (matchService.isGraceActive(arena)) {
            e.setCancelled(true);
            msg.send(attacker, "pvp_grace");
            return;
        }

        // Team friendly-fire check (if both are in same team and friendly fire is off)
        if (teams != null && !arena.isFriendlyFireAllowed()) {
            if (!teams.isFriendlyFire(attacker.getUniqueId(), victim.getUniqueId())) {
                e.setCancelled(true);
                msg.send(attacker, "friendly_fire_disabled");
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onAnyDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof org.bukkit.entity.Player p)) return;
        var arenaOpt = registry.findByWorld(p.getWorld());
        if (arenaOpt.isEmpty()) return;
        var a = arenaOpt.get();
        if (a.getSpectators().contains(p.getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        Player killer = p.getKiller();
        if (killer != null) {
            // Count kill for killer and death for victim
            if (stats != null) {
                stats.incrementKill(killer.getUniqueId());
                stats.incrementDeath(p.getUniqueId());
            }
        }
        Optional<Arena> arenaOpt = registry.findByWorld(p.getWorld());
        if (arenaOpt.isEmpty()) return;
        Arena arena = arenaOpt.get();
        if (!arena.getPlayers().contains(p.getUniqueId())) return;

        e.setKeepInventory(arena.isKeepInventory());
        if (arena.isKeepInventory()) {
            e.getDrops().clear();
            e.setDroppedExp(0);
        }
        // Mark eliminated on next tick (after respawn handling)
        UUID id = p.getUniqueId();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            arena.getPlayers().remove(id);
            if (arena.getEnd() != null) {
                Player pl = Bukkit.getPlayer(id);
                if (pl != null) pl.teleport(arena.getEnd());
            }
            matchService.onEliminated(arena, id);
        }, 1L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        Optional<Arena> arenaOpt = registry.findByWorld(p.getWorld());
        if (arenaOpt.isEmpty()) return;
        Arena arena = arenaOpt.get();
        if (!arena.getPlayers().remove(p.getUniqueId()) && !arena.getSpectators().remove(p.getUniqueId())) return;
        matchService.onEliminated(arena, p.getUniqueId());
    }
}
