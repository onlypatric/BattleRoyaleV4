package dev.patric.battleroyale.core;

import dev.patric.battleroyale.BattleRoyalePlugin;
import org.bukkit.World;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class ArenaRegistry {
    private final BattleRoyalePlugin plugin;
    private final Map<String, Arena> arenas = new ConcurrentHashMap<>();

    public ArenaRegistry(BattleRoyalePlugin plugin) {
        this.plugin = plugin;
        // Seed with a default arena name for initial testing
        arenas.putIfAbsent("arena", new Arena("arena"));
    }

    public Optional<Arena> get(String name) {
        return Optional.ofNullable(arenas.get(name.toLowerCase(Locale.ROOT)));
    }

    public Collection<Arena> all() { return arenas.values(); }

    public Arena ensure(String name) {
        return arenas.computeIfAbsent(name.toLowerCase(Locale.ROOT), Arena::new);
    }

    public boolean remove(String name) {
        return arenas.remove(name.toLowerCase(Locale.ROOT)) != null;
    }

    public boolean isInArena(UUID playerId) {
        return arenas.values().stream().anyMatch(a -> a.getPlayers().contains(playerId) || a.getSpectators().contains(playerId));
    }

    public Optional<Arena> findByWorld(World world) {
        return arenas.values().stream().filter(a -> world.getName().equalsIgnoreCase(a.getWorldName())).findFirst();
    }

    public void clear() {
        arenas.clear();
    }
}
