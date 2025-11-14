package dev.patric.battleroyale.listeners;

import dev.patric.battleroyale.core.ArenaRegistry;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;

public class ProtectionListener implements Listener {
    private final ArenaRegistry registry;

    public ProtectionListener(ArenaRegistry registry) {
        this.registry = registry;
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (e.getPlayer().hasPermission("hg.admin")) return;
        var arenaOpt = registry.findByWorld(e.getBlock().getWorld());
        if (arenaOpt.isPresent()) {
            var a = arenaOpt.get();
            boolean participant = a.getPlayers().contains(e.getPlayer().getUniqueId()) || a.getSpectators().contains(e.getPlayer().getUniqueId());
            if (!participant) return;
            var type = e.getBlock().getType();
            if (a.isBlockBreakAllowed()) {
                if (a.getBlockBreakBlacklist().contains(type)) {
                    e.setCancelled(true);
                }
                return;
            }
            if (a.getBlockBreakWhitelist().contains(type)) return;
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (e.getPlayer().hasPermission("hg.admin")) return;
        var arenaOpt = registry.findByWorld(e.getBlock().getWorld());
        if (arenaOpt.isPresent()) {
            var a = arenaOpt.get();
            if ((a.getPlayers().contains(e.getPlayer().getUniqueId()) || a.getSpectators().contains(e.getPlayer().getUniqueId())) && !a.isBlockPlaceAllowed()) {
                e.setCancelled(true);
            }
        }
    }
}
