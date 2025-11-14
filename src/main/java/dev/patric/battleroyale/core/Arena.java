package dev.patric.battleroyale.core;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;

import java.util.*;

public class Arena {
    private final String name;
    private String worldName;
    private boolean enabled = false;
    private boolean locked = false;
    private final Set<UUID> players = new HashSet<>();
    private final Set<UUID> spectators = new HashSet<>();
    private final List<Location> spawns = new ArrayList<>();

    private Location lobby;
    private Location end;
    private Location spectatorSpawn;

    // Simple match config for v1
    private int minPlayers = 2;
    private int lobbyCountdownSeconds = 15;
    private int graceSeconds = 10;
    private int maxPlayers = 24;
    private boolean autostart = true;

    // HUD toggles
    private boolean hudScoreboard = true;
    private boolean hudActionbar = true;
    private boolean hudBossbar = false;

    // Rule toggles
    private boolean pvpEnabled = true;
    private boolean friendlyFire = false;
    private boolean naturalRegen = true;
    private boolean keepInventory = false;
    private boolean fallDamage = true;
    private boolean hunger = true;
    private boolean blockBreakAllowed = false;
    private boolean blockPlaceAllowed = false;
    private boolean teamsAllowed = true;
    private final Set<Material> blockBreakWhitelist = new HashSet<>();
    private final Set<Material> blockBreakBlacklist = new HashSet<>();

    // Spectator toggles
    private boolean spectatorCanPickup = false;
    private boolean spectatorCanInteract = false;

    // Signs
    private final java.util.Set<org.bukkit.Location> joinSigns = new java.util.HashSet<>();
    private final java.util.Set<org.bukkit.Location> leaveSigns = new java.util.HashSet<>();
    private final java.util.Set<org.bukkit.Location> spectateSigns = new java.util.HashSet<>();

    // Flow definition (single active flow for v1)
    private GameFlow flow = new GameFlow();
    private final dev.patric.battleroyale.core.loot.LootSystem loot = new dev.patric.battleroyale.core.loot.LootSystem();

    // Airdrops (v2)
    public static class AirdropLocation { public org.bukkit.Location loc; public String profile; }
    public static class AirdropSystem {
        public final java.util.Map<String, dev.patric.battleroyale.core.loot.LootTier> tiers = new java.util.LinkedHashMap<>();
        public final java.util.Map<String, dev.patric.battleroyale.core.loot.LootProfile> profiles = new java.util.LinkedHashMap<>();
        public final java.util.List<AirdropLocation> locations = new java.util.ArrayList<>();
        public boolean enabled = true;
        public int intervalSeconds = 120;
        public int dropHeight = 200;
        public double speed = 0.5;
        public boolean hologram = false;
    }
    private final AirdropSystem airdrop = new AirdropSystem();

    public Arena(String name) {
        this.name = name;
    }

    public String getName() { return name; }

    public Optional<World> world() { return Optional.ofNullable(worldName).map(Bukkit::getWorld); }
    public void setWorldName(String worldName) { this.worldName = worldName; }
    public String getWorldName() { return worldName; }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isLocked() { return locked; }
    public void setLocked(boolean locked) { this.locked = locked; }

    public Set<UUID> getPlayers() { return players; }
    public Set<UUID> getSpectators() { return spectators; }
    public List<Location> getSpawns() { return spawns; }

    public Location getLobby() { return lobby; }
    public void setLobby(Location lobby) { this.lobby = lobby; }
    public Location getEnd() { return end; }
    public void setEnd(Location end) { this.end = end; }
    public Location getSpectatorSpawn() { return spectatorSpawn; }
    public void setSpectatorSpawn(Location spectatorSpawn) { this.spectatorSpawn = spectatorSpawn; }

    public int getMinPlayers() { return minPlayers; }
    public void setMinPlayers(int minPlayers) { this.minPlayers = minPlayers; }
    public int getLobbyCountdownSeconds() { return lobbyCountdownSeconds; }
    public void setLobbyCountdownSeconds(int lobbyCountdownSeconds) { this.lobbyCountdownSeconds = lobbyCountdownSeconds; }
    public int getGraceSeconds() { return graceSeconds; }
    public void setGraceSeconds(int graceSeconds) { this.graceSeconds = graceSeconds; }
    public int getMaxPlayers() { return maxPlayers; }
    public void setMaxPlayers(int maxPlayers) { this.maxPlayers = Math.max(1, maxPlayers); }

    public GameFlow getFlow() { return flow; }
    public void setFlow(GameFlow flow) { this.flow = flow; }
    public dev.patric.battleroyale.core.loot.LootSystem getLoot() { return loot; }
    public AirdropSystem getAirdrop() { return airdrop; }

    public boolean isAutostart() { return autostart; }
    public void setAutostart(boolean autostart) { this.autostart = autostart; }

    public boolean isHudScoreboard() { return hudScoreboard; }
    public void setHudScoreboard(boolean hudScoreboard) { this.hudScoreboard = hudScoreboard; }
    public boolean isHudActionbar() { return hudActionbar; }
    public void setHudActionbar(boolean hudActionbar) { this.hudActionbar = hudActionbar; }
    public boolean isHudBossbar() { return hudBossbar; }
    public void setHudBossbar(boolean hudBossbar) { this.hudBossbar = hudBossbar; }

    public boolean isPvpEnabled() { return pvpEnabled; }
    public void setPvpEnabled(boolean pvpEnabled) { this.pvpEnabled = pvpEnabled; }
    public boolean isFriendlyFireAllowed() { return friendlyFire; }
    public void setFriendlyFireAllowed(boolean friendlyFire) { this.friendlyFire = friendlyFire; }
    public boolean isNaturalRegenEnabled() { return naturalRegen; }
    public void setNaturalRegenEnabled(boolean naturalRegen) { this.naturalRegen = naturalRegen; }
    public boolean isKeepInventory() { return keepInventory; }
    public void setKeepInventory(boolean keepInventory) { this.keepInventory = keepInventory; }
    public boolean isFallDamageEnabled() { return fallDamage; }
    public void setFallDamageEnabled(boolean fallDamage) { this.fallDamage = fallDamage; }
    public boolean isHungerEnabled() { return hunger; }
    public void setHungerEnabled(boolean hunger) { this.hunger = hunger; }
    public boolean isBlockBreakAllowed() { return blockBreakAllowed; }
    public void setBlockBreakAllowed(boolean blockBreakAllowed) { this.blockBreakAllowed = blockBreakAllowed; }
    public boolean isBlockPlaceAllowed() { return blockPlaceAllowed; }
    public void setBlockPlaceAllowed(boolean blockPlaceAllowed) { this.blockPlaceAllowed = blockPlaceAllowed; }
    public Set<Material> getBlockBreakWhitelist() { return blockBreakWhitelist; }
    public Set<Material> getBlockBreakBlacklist() { return blockBreakBlacklist; }
    public boolean isSpectatorCanPickup() { return spectatorCanPickup; }
    public void setSpectatorCanPickup(boolean spectatorCanPickup) { this.spectatorCanPickup = spectatorCanPickup; }
    public boolean isSpectatorCanInteract() { return spectatorCanInteract; }
    public void setSpectatorCanInteract(boolean spectatorCanInteract) { this.spectatorCanInteract = spectatorCanInteract; }
    public boolean isTeamsAllowed() { return teamsAllowed; }
    public void setTeamsAllowed(boolean teamsAllowed) { this.teamsAllowed = teamsAllowed; }

    public java.util.Set<org.bukkit.Location> getJoinSigns() { return joinSigns; }
    public java.util.Set<org.bukkit.Location> getLeaveSigns() { return leaveSigns; }
    public java.util.Set<org.bukkit.Location> getSpectateSigns() { return spectateSigns; }
}
