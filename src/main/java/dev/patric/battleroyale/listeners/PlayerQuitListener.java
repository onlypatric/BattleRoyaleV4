package dev.patric.battleroyale.listeners;

import dev.patric.battleroyale.core.Arena;
import dev.patric.battleroyale.core.ArenaRegistry;
import dev.patric.battleroyale.core.MatchService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerQuitListener implements Listener {
    private final ArenaRegistry registry;
    private final MatchService matchService;
    public PlayerQuitListener(ArenaRegistry registry, MatchService matchService) {
        this.registry = registry; this.matchService = matchService;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        var p = e.getPlayer();
        for (Arena a : registry.all()) {
            if (a.getPlayers().remove(p.getUniqueId()) || a.getSpectators().remove(p.getUniqueId())) {
                p.setAllowFlight(false); p.setFlying(false);
                matchService.detachHud(p.getUniqueId());
                break;
            }
        }
    }
}

