package dev.patric.battleroyale.core.loot;

import java.util.LinkedHashMap;
import java.util.Map;

public class LootProfile {
    public String name;
    // tierName -> rolls
    public final Map<String, Integer> tiers = new LinkedHashMap<>();

    public LootProfile(String name) { this.name = name; }
}

