package dev.patric.battleroyale.listeners;

import dev.patric.battleroyale.core.Arena;
import dev.patric.battleroyale.core.ArenaRegistry;
import dev.patric.battleroyale.core.MatchService;
import dev.patric.battleroyale.core.ScoreboardService;
import dev.patric.battleroyale.i18n.MessageService;
import dev.patric.battleroyale.ui.HotbarGui;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;

public class HotbarGuiListener implements Listener {
    private final ArenaRegistry registry;
    private final MatchService match;
    private final ScoreboardService scoreboard;
    private final MessageService msg;

    public HotbarGuiListener(ArenaRegistry registry, MatchService match, ScoreboardService scoreboard, MessageService msg) {
        this.registry = registry;
        this.match = match;
        this.scoreboard = scoreboard;
        this.msg = msg;
    }

    private Optional<Arena> arenaOf(Player p) {
        for (Arena a : registry.all()) {
            if (a.getPlayers().contains(p.getUniqueId()) || a.getSpectators().contains(p.getUniqueId())) return Optional.of(a);
        }
        return Optional.empty();
    }

    @EventHandler(ignoreCancelled = true)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK && e.getAction() != Action.LEFT_CLICK_AIR && e.getAction() != Action.LEFT_CLICK_BLOCK)
            return;
        ItemStack it = e.getItem();
        String action = HotbarGui.resolveAction(it);
        if (action == null) return;
        Player p = e.getPlayer();
        var aopt = arenaOf(p); if (aopt.isEmpty()) return;
        Arena a = aopt.get();
        switch (action) {
            case HotbarGui.ACTION_LEAVE -> {
                p.performCommand("hg leave");
                e.setCancelled(true);
            }
            case HotbarGui.ACTION_SPECTATE -> {
                p.performCommand("hg spectate " + a.getName());
                e.setCancelled(true);
            }
            case HotbarGui.ACTION_HUD -> {
                HotbarGui.openHudMenu(msg, scoreboard, p);
                e.setCancelled(true);
            }
            case HotbarGui.ACTION_SPECTATE_OFF -> {
                p.performCommand("hg spectate off");
                e.setCancelled(true);
            }
            case HotbarGui.ACTION_TP_MENU -> {
                HotbarGui.openTeleportMenu(registry, a, p, msg);
                e.setCancelled(true);
            }
            case HotbarGui.ACTION_SPEED_UP -> {
                float now = p.getFlySpeed();
                p.setFlySpeed(Math.min(1.0f, now + 0.05f));
                msg.send(p, "spectate_speed_set", java.util.Map.of("speed", String.format("%.2f", p.getFlySpeed())));
                e.setCancelled(true);
            }
            case HotbarGui.ACTION_SPEED_DOWN -> {
                float now = p.getFlySpeed();
                p.setFlySpeed(Math.max(0.05f, now - 0.05f));
                msg.send(p, "spectate_speed_set", java.util.Map.of("speed", String.format("%.2f", p.getFlySpeed())));
                e.setCancelled(true);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMenuClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        var holder = e.getInventory().getHolder();
        if (holder instanceof HotbarGui.TeleportMenuHolder tele) {
            e.setCancelled(true);
            ItemStack it = e.getCurrentItem(); if (it == null || !it.hasItemMeta()) return;
            var arenaOpt = registry.get(tele.arenaName()); if (arenaOpt.isEmpty()) return;
            Arena arena = arenaOpt.get();
            String action = HotbarGui.resolveAction(it);
            if (action != null) {
                if (action.equals(HotbarGui.ACTION_TP_PREV)) { HotbarGui.openTeleportMenu(registry, arena, p, msg, Math.max(0, tele.page()-1)); return; }
                if (action.equals(HotbarGui.ACTION_TP_NEXT)) { HotbarGui.openTeleportMenu(registry, arena, p, msg, tele.page()+1); return; }
                if (action.equals(HotbarGui.ACTION_TP_CLOSE)) { p.closeInventory(); return; }
            }
            if (it.getType() == Material.PLAYER_HEAD) {
                String targetName = ChatColor.stripColor(it.getItemMeta().getDisplayName()); if (targetName == null || targetName.isEmpty()) return;
                Player target = Bukkit.getPlayerExact(targetName); if (target == null) return;
                if (e.getClick() == ClickType.RIGHT) {
                    p.performCommand("hg follow " + target.getName());
                } else {
                    p.teleport(target.getLocation());
                    p.closeInventory();
                }
            }
        } else if (holder instanceof HotbarGui.HudMenuHolder) {
            e.setCancelled(true);
            ItemStack it = e.getCurrentItem(); if (it == null || !it.hasItemMeta()) return;
            String action = HotbarGui.resolveAction(it);
            if (action == null) {
                if (it.getType() == Material.BARRIER) p.closeInventory();
                return;
            }
            switch (action) {
                case HotbarGui.ACTION_HUD_SCOREBOARD -> {
                    scoreboard.setScoreboardEnabled(p.getUniqueId(), !scoreboard.isScoreboardEnabled(p.getUniqueId()));
                    HotbarGui.openHudMenu(msg, scoreboard, p);
                }
                case HotbarGui.ACTION_HUD_BOSSBAR -> {
                    scoreboard.setBossbarEnabled(p.getUniqueId(), !scoreboard.isBossbarEnabled(p.getUniqueId()));
                    HotbarGui.openHudMenu(msg, scoreboard, p);
                }
                case HotbarGui.ACTION_HUD_ACTIONBAR -> {
                    scoreboard.setActionbarEnabled(p.getUniqueId(), !scoreboard.isActionbarEnabled(p.getUniqueId()));
                    HotbarGui.openHudMenu(msg, scoreboard, p);
                }
                default -> {
                    if (it.getType() == Material.BARRIER) p.closeInventory();
                }
            }
        }
    }
}
