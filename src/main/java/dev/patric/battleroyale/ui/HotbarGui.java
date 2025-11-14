package dev.patric.battleroyale.ui;

import dev.patric.battleroyale.core.Arena;
import dev.patric.battleroyale.core.ArenaRegistry;
import dev.patric.battleroyale.core.ScoreboardService;
import dev.patric.battleroyale.i18n.MessageService;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public final class HotbarGui {
    private HotbarGui() {}

    public static final String ACTION_LEAVE = "br:leave";
    public static final String ACTION_SPECTATE = "br:spectate";
    public static final String ACTION_HUD = "br:hud";
    public static final String ACTION_SPECTATE_OFF = "br:spectate_off";
    public static final String ACTION_TP_MENU = "br:tp_menu";
    public static final String ACTION_SPEED_UP = "br:speed_up";
    public static final String ACTION_SPEED_DOWN = "br:speed_down";
    public static final String ACTION_TP_PREV = "br:tp_prev";
    public static final String ACTION_TP_NEXT = "br:tp_next";
    public static final String ACTION_TP_CLOSE = "br:tp_close";
    public static final String ACTION_HUD_SCOREBOARD = "br:hud_scoreboard";
    public static final String ACTION_HUD_BOSSBAR = "br:hud_bossbar";
    public static final String ACTION_HUD_ACTIONBAR = "br:hud_actionbar";
    private static NamespacedKey ACTION_KEY;

    public static void init(org.bukkit.plugin.Plugin plugin) {
        ACTION_KEY = new NamespacedKey(plugin, "hotbar-action");
    }

    public static void giveLobby(Arena arena, Player p, MessageService msg) {
        set(p, 8, make(Material.BARRIER, msg.legacy("gui.hotbar.leave_name"), lore(msg, "gui.hotbar.leave_lore"), ACTION_LEAVE));
        set(p, 7, make(Material.ENDER_EYE, msg.legacy("gui.hotbar.spectate_name"), lore(msg, "gui.hotbar.spectate_lore"), ACTION_SPECTATE));
        set(p, 4, make(Material.PAPER, msg.legacy("gui.hotbar.hud_name"), lore(msg, "gui.hotbar.hud_lore"), ACTION_HUD));
    }

    public static void giveSpectator(Arena arena, Player p, MessageService msg) {
        set(p, 8, make(Material.BARRIER, msg.legacy("gui.hotbar.spectate_off_name"), lore(msg, "gui.hotbar.spectate_off_lore"), ACTION_SPECTATE_OFF));
        set(p, 0, make(Material.COMPASS, msg.legacy("gui.hotbar.teleport_name"), lore(msg, "gui.hotbar.teleport_lore"), ACTION_TP_MENU));
        set(p, 1, make(Material.SUGAR, msg.legacy("gui.hotbar.speed_up_name"), lore(msg, "gui.hotbar.speed_up_lore"), ACTION_SPEED_UP));
        set(p, 2, make(Material.SLIME_BALL, msg.legacy("gui.hotbar.speed_down_name"), lore(msg, "gui.hotbar.speed_down_lore"), ACTION_SPEED_DOWN));
    }

    public static void clear(Player p) {
        var inv = p.getInventory();
        for (int i=0;i<9;i++) {
            var it = inv.getItem(i);
            if (resolveAction(it) != null) inv.setItem(i, null);
        }
    }

    public static void openTeleportMenu(ArenaRegistry reg, Arena arena, Player viewer, MessageService msg) { openTeleportMenu(reg, arena, viewer, msg, 0); }

    public static void openTeleportMenu(ArenaRegistry reg, Arena arena, Player viewer, MessageService msg, int page) {
        page = Math.max(0, page);
        int pageSize = 45; // 5 rows for players, last row for controls
        Inventory inv = Bukkit.createInventory(new TeleportMenuHolder(arena.getName(), page), 54, msg.legacy("gui.teleport.title", java.util.Map.of("page", String.valueOf(page))));
        List<Player> targets = new ArrayList<>();
        for (var id : arena.getPlayers()) {
            var pl = Bukkit.getPlayer(id);
            if (pl != null && pl.isOnline()) targets.add(pl);
        }
        int start = page * pageSize;
        int end = Math.min(targets.size(), start + pageSize);
        int slot = 0;
        for (int i=start;i<end && slot < 45;i++) {
            Player t = targets.get(i);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            ItemMeta meta = head.getItemMeta();
            meta.setDisplayName(msg.legacy("gui.teleport.player_name", java.util.Map.of("name", t.getName())));
            List<String> lore = new ArrayList<>();
            int hp = (int) Math.ceil(t.getHealth());
            lore.add(msg.legacy("gui.teleport.hp", java.util.Map.of("value", String.valueOf(hp))));
            lore.add(msg.legacy("gui.teleport.left_click"));
            lore.add(msg.legacy("gui.teleport.right_click"));
            meta.setLore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            head.setItemMeta(meta);
            inv.setItem(slot++, head);
        }
        // Controls
        if (page > 0) inv.setItem(45, make(Material.ARROW, msg.legacy("gui.teleport.prev"), List.of(msg.legacy("gui.teleport.prev_lore", java.util.Map.of("page", String.valueOf(page-1)))), ACTION_TP_PREV));
        if (end < targets.size()) inv.setItem(53, make(Material.ARROW, msg.legacy("gui.teleport.next"), List.of(msg.legacy("gui.teleport.next_lore", java.util.Map.of("page", String.valueOf(page+1)))), ACTION_TP_NEXT));
        inv.setItem(49, make(Material.BARRIER, msg.legacy("gui.teleport.close"), null, ACTION_TP_CLOSE));
        viewer.openInventory(inv);
    }

    public static void openHudMenu(MessageService msg, ScoreboardService sb, Player p) {
        Inventory inv = Bukkit.createInventory(new HudMenuHolder(), 27, msg.legacy("gui.hud.title"));
        boolean sc = sb.isScoreboardEnabled(p.getUniqueId());
        boolean bb = sb.isBossbarEnabled(p.getUniqueId());
        boolean ab = sb.isActionbarEnabled(p.getUniqueId());
        inv.setItem(11, make(sc ? Material.LIME_DYE : Material.GRAY_DYE, msg.legacy("gui.hud.scoreboard", java.util.Map.of("state", state(msg, sc))), null, ACTION_HUD_SCOREBOARD));
        inv.setItem(13, make(bb ? Material.LIME_DYE : Material.GRAY_DYE, msg.legacy("gui.hud.bossbar", java.util.Map.of("state", state(msg, bb))), null, ACTION_HUD_BOSSBAR));
        inv.setItem(15, make(ab ? Material.LIME_DYE : Material.GRAY_DYE, msg.legacy("gui.hud.actionbar", java.util.Map.of("state", state(msg, ab))), null, ACTION_HUD_ACTIONBAR));
        inv.setItem(26, make(Material.BARRIER, msg.legacy("gui.hud.close"), null, ACTION_TP_CLOSE));
        p.openInventory(inv);
    }

    private static ItemStack make(Material mat, String name, List<String> lore, String actionId) {
        ItemStack it = new ItemStack(mat);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(name);
        if (lore != null) m.setLore(lore);
        m.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        if (actionId != null && ACTION_KEY != null) m.getPersistentDataContainer().set(ACTION_KEY, PersistentDataType.STRING, actionId);
        it.setItemMeta(m);
        return it;
    }

    private static void set(Player p, int slot, ItemStack it) { p.getInventory().setItem(slot, it); }

    private static List<String> lore(MessageService msg, String key) {
        String value = msg.legacy(key);
        if (value == null || value.equals(key)) return null;
        return List.of(value);
    }

    private static String state(MessageService msg, boolean value) {
        return msg.legacy(value ? "gui.state.on" : "gui.state.off");
    }

    public static String resolveAction(ItemStack item) {
        if (item == null || ACTION_KEY == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(ACTION_KEY, PersistentDataType.STRING);
    }

    public static class TeleportMenuHolder implements InventoryHolder {
        private final String arenaName;
        private final int page;

        public TeleportMenuHolder(String arenaName, int page) {
            this.arenaName = arenaName;
            this.page = page;
        }

        public String arenaName() { return arenaName; }
        public int page() { return page; }

        @Override
        public Inventory getInventory() { return null; }
    }

    public static class HudMenuHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() { return null; }
    }
}
