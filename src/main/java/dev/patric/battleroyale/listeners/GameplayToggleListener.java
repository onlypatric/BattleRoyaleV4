package dev.patric.battleroyale.listeners;

import dev.patric.battleroyale.core.Arena;
import dev.patric.battleroyale.core.ArenaRegistry;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;

import java.util.Optional;

public class GameplayToggleListener implements Listener {
    private final ArenaRegistry registry;
    public GameplayToggleListener(ArenaRegistry registry) { this.registry = registry; }

    private Optional<Arena> arena(Player p) {
        return registry.all().stream().filter(a -> a.getPlayers().contains(p.getUniqueId()) || a.getSpectators().contains(p.getUniqueId())).findFirst();
    }

    @EventHandler(ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        var arenaOpt = arena(p); if (arenaOpt.isEmpty()) return;
        var a = arenaOpt.get();
        if (!a.isHungerEnabled()) {
            e.setFoodLevel(20);
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onRegain(EntityRegainHealthEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        var arenaOpt = arena(p); if (arenaOpt.isEmpty()) return;
        var a = arenaOpt.get();
        if (!a.isNaturalRegenEnabled()) {
            switch (e.getRegainReason()) {
                case SATIATED, REGEN, EATING, MAGIC_REGEN -> e.setCancelled(true);
                default -> {}
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFall(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        var arenaOpt = arena(p); if (arenaOpt.isEmpty()) return;
        var a = arenaOpt.get();
        if (!a.isFallDamageEnabled()) {
            e.setCancelled(true);
        }
    }
}

