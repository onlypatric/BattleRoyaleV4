package dev.patric.battleroyale.core.loot;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class LootTier {
    public String name;
    public int weight = 1;
    public final List<LootItem> items = new ArrayList<>();

    public LootTier(String name, int weight) {
        this.name = name;
        this.weight = Math.max(1, weight);
    }

    public LootItem roll(Random rnd) {
        int total = items.stream().mapToInt(i -> i.weight).sum();
        if (total <= 0) return null;
        int r = rnd.nextInt(total);
        int acc = 0;
        for (LootItem li : items) { acc += li.weight; if (r < acc) return li; }
        return items.isEmpty() ? null : items.get(0);
    }
}

