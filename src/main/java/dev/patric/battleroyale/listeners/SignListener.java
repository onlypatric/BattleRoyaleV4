package dev.patric.battleroyale.listeners;

import dev.patric.battleroyale.core.Arena;
import dev.patric.battleroyale.core.ArenaRegistry;
import dev.patric.battleroyale.core.MatchService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.block.Sign;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

public class SignListener implements Listener {
    private final ArenaRegistry registry;
    private final MatchService matchService;

    public SignListener(ArenaRegistry registry, MatchService matchService) {
        this.registry = registry;
        this.matchService = matchService;
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getClickedBlock() == null) return;
        Material type = e.getClickedBlock().getType();
        if (!type.name().endsWith("_SIGN") && !type.name().endsWith("_WALL_SIGN")) return;
        Player p = e.getPlayer();
        var loc = e.getClickedBlock().getLocation();
        for (Arena a : registry.all()) {
            if (a.getJoinSigns().contains(loc)) { e.setCancelled(true); p.performCommand("hg join "+a.getName()); return; }
            if (a.getLeaveSigns().contains(loc)) { e.setCancelled(true); p.performCommand("hg leave"); return; }
            if (a.getSpectateSigns().contains(loc)) { e.setCancelled(true); p.performCommand("hg spectate "+a.getName()); return; }
        }
    }
}

