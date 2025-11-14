package dev.patric.battleroyale.core.loot;

import org.bukkit.Location;

import java.util.*;

public class LootSystem {
    public final Map<String, LootTier> tiers = new LinkedHashMap<>();
    public final Map<String, LootProfile> profiles = new LinkedHashMap<>();
    public final Map<Location, String> chestBindings = new HashMap<>();
}

