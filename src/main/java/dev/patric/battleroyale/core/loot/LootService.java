package dev.patric.battleroyale.core.loot;

import dev.patric.battleroyale.core.Arena;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public class LootService {
    private final Random rnd = new Random();

    public List<ItemStack> generateForProfile(Arena arena, String profileName) {
        var profile = arena.getLoot().profiles.get(profileName);
        if (profile == null) return List.of();
        List<ItemStack> out = new ArrayList<>();
        for (var e : profile.tiers.entrySet()) {
            String tierName = e.getKey();
            int rolls = e.getValue();
            var tier = arena.getLoot().tiers.get(tierName);
            if (tier == null) continue;
            for (int i=0;i<rolls;i++) {
                var li = tier.roll(rnd);
                if (li != null) out.add(new ItemStack(li.material, 1));
            }
        }
        return out;
    }

    public void refillAll(Arena arena) {
        for (var e : arena.getLoot().chestBindings.entrySet()) {
            Block b = e.getKey().getBlock();
            if (!(b.getState() instanceof Container c)) continue;
            String profile = e.getValue();
            fillInventory(c.getInventory(), generateForProfile(arena, profile));
        }
    }

    public void refillAllThrottled(org.bukkit.plugin.Plugin plugin, Arena arena, int perTick) {
        java.util.List<java.util.Map.Entry<org.bukkit.Location, String>> list = new java.util.ArrayList<>(arena.getLoot().chestBindings.entrySet());
        if (list.isEmpty()) return;
        final int[] index = {0};
        org.bukkit.Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            int processed = 0;
            while (processed < Math.max(1, perTick) && index[0] < list.size()) {
                var e = list.get(index[0]++);
                Block b = e.getKey().getBlock();
                if (b.getState() instanceof Container c) {
                    String profile = e.getValue();
                    fillInventory(c.getInventory(), generateForProfile(arena, profile));
                }
                processed++;
            }
            if (index[0] >= list.size()) task.cancel();
        }, 1L, 1L);
    }

    public void previewTo(PlayerLike player, List<ItemStack> items) {
        Inventory inv = Bukkit.createInventory(null, 27, "Preview");
        fillInventory(inv, items);
        player.openInventory(inv);
    }

    private void fillInventory(Inventory inv, List<ItemStack> items) {
        inv.clear();
        List<Integer> slots = new ArrayList<>();
        for (int i=0;i<inv.getSize();i++) slots.add(i);
        Collections.shuffle(slots, rnd);
        int idx = 0;
        for (ItemStack it : items) {
            if (idx >= slots.size()) break;
            inv.setItem(slots.get(idx++), it);
        }
    }

    public interface PlayerLike {
        void openInventory(Inventory inventory);
    }
}
