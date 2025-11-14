package dev.patric.battleroyale.core.loot;

import org.bukkit.Material;

public class LootItem {
    public Material material;
    public int weight;

    public LootItem(Material material, int weight) {
        this.material = material;
        this.weight = Math.max(1, weight);
    }
}

