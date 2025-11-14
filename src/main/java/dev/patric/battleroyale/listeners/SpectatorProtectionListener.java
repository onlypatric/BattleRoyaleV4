package dev.patric.battleroyale.listeners;

import dev.patric.battleroyale.core.ArenaRegistry;
import dev.patric.battleroyale.core.Arena;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;

public class SpectatorProtectionListener implements Listener {
    private final ArenaRegistry registry;
    public SpectatorProtectionListener(ArenaRegistry registry) { this.registry = registry; }

    private java.util.Optional<Arena> arenaForSpectator(org.bukkit.entity.Player p) {
        return registry.findByWorld(p.getWorld()).filter(a -> a.getSpectators().contains(p.getUniqueId()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof org.bukkit.entity.Player p) {
            var arenaOpt = arenaForSpectator(p);
            if (arenaOpt.isPresent() && !arenaOpt.get().isSpectatorCanPickup()) {
                e.setCancelled(true);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        var arenaOpt = arenaForSpectator(e.getPlayer());
        if (arenaOpt.isPresent() && !arenaOpt.get().isSpectatorCanInteract()) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof org.bukkit.entity.Player p) {
            var arenaOpt = arenaForSpectator(p);
            if (arenaOpt.isPresent() && !arenaOpt.get().isSpectatorCanInteract()) {
                e.setCancelled(true);
            }
        }
    }
}
