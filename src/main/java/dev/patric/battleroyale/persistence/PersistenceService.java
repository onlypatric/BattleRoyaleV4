package dev.patric.battleroyale.persistence;

import dev.patric.battleroyale.core.Arena;
import dev.patric.battleroyale.core.ArenaRegistry;
import dev.patric.battleroyale.core.GameFlow;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PersistenceService {
    private final File root;
    private final File teamsFile;

    public PersistenceService(File dataFolder) {
        this.root = new File(dataFolder, "arenas");
        this.root.mkdirs();
        this.teamsFile = new File(dataFolder, "teams.yml");
    }

    public void saveAll(ArenaRegistry registry) {
        var snaps = snapshotAll(registry);
        writeAllSnapshots(snaps);
    }

    public void saveTeams(dev.patric.battleroyale.core.TeamService teams) {
        YamlConfiguration y = new YamlConfiguration();
        var all = new java.util.LinkedHashMap<String, Object>();
        for (var e : teamsSnapshot(teams).entrySet()) all.put(e.getKey(), e.getValue());
        y.set("teams", all);
        try { y.save(teamsFile); } catch (IOException ignored) {}
    }

    public void loadTeams(dev.patric.battleroyale.core.TeamService teams) {
        if (!teamsFile.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(teamsFile);
        var sec = y.getConfigurationSection("teams"); if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            var tsec = sec.getConfigurationSection(key); if (tsec == null) continue;
            java.util.UUID leader = java.util.UUID.fromString(tsec.getString("leader"));
            dev.patric.battleroyale.core.TeamService.Team t;
            try { t = teams.createTeam(leader, key); } catch (Exception ex) { continue; }
            t.friendlyFire = tsec.getBoolean("friendlyFire", false);
            var list = tsec.getStringList("members");
            for (String s : list) {
                try { java.util.UUID id = java.util.UUID.fromString(s); if (!t.members.contains(id)) { t.members.add(id); }
                    // map member
                    var field = dev.patric.battleroyale.core.TeamService.class.getDeclaredField("byMember");
                    field.setAccessible(true);
                    ((java.util.Map<java.util.UUID,String>)field.get(teams)).put(id, key.toLowerCase(java.util.Locale.ROOT));
                } catch (Exception ignored) {}
            }
        }
    }

    public void saveArena(Arena a) {
        File f = fileFor(a.getName());
        YamlConfiguration y = serializeArena(a);
        try { y.save(f); } catch (IOException e) { e.printStackTrace(); }
    }

    public YamlConfiguration serializeArena(Arena a) {
        YamlConfiguration y = new YamlConfiguration();
        y.set("world", a.getWorldName());
        y.set("enabled", a.isEnabled());
        y.set("locked", a.isLocked());
        y.set("minPlayers", a.getMinPlayers());
        y.set("lobbyCountdownSeconds", a.getLobbyCountdownSeconds());
        y.set("graceSeconds", a.getGraceSeconds());
        y.set("maxPlayers", a.getMaxPlayers());
        y.set("autostart", a.isAutostart());
        y.set("hud.scoreboard", a.isHudScoreboard());
        y.set("hud.actionbar", a.isHudActionbar());
        y.set("hud.bossbar", a.isHudBossbar());
        y.set("rules.pvp", a.isPvpEnabled());
        y.set("rules.friendlyfire", a.isFriendlyFireAllowed());
        y.set("rules.natural-regen", a.isNaturalRegenEnabled());
        y.set("rules.keep-inventory", a.isKeepInventory());
        y.set("rules.fall-damage", a.isFallDamageEnabled());
        y.set("rules.hunger", a.isHungerEnabled());
        y.set("rules.block-break", a.isBlockBreakAllowed());
        y.set("rules.block-place", a.isBlockPlaceAllowed());
        y.set("rules.block-whitelist", a.getBlockBreakWhitelist().stream().map(Enum::name).toList());
        y.set("rules.block-blacklist", a.getBlockBreakBlacklist().stream().map(Enum::name).toList());
        y.set("rules.spectator-pickup", a.isSpectatorCanPickup());
        y.set("rules.spectator-interact", a.isSpectatorCanInteract());
        y.set("rules.teams", a.isTeamsAllowed());
        setLoc(y, "lobby", a.getLobby());
        setLoc(y, "end", a.getEnd());
        setLoc(y, "spectator", a.getSpectatorSpawn());
        // Spawns
        List<Object> sp = new ArrayList<>();
        for (Location l : a.getSpawns()) sp.add(asMap(l));
        y.set("spawns", sp);
        // Flow
        if (a.getFlow() != null) {
            if (a.getFlow().getCenter() != null) y.set("flow.center", asMap(a.getFlow().getCenter()));
            // centers list + randomize
            if (!a.getFlow().getCenters().isEmpty()) {
                var list = new ArrayList<Object>(); for (var lc : a.getFlow().getCenters()) list.add(asMap(lc));
                y.set("flow.centers", list);
            }
            y.set("flow.centerRandomize", a.getFlow().isCenterRandomize());
            List<Object> steps = new ArrayList<>();
            for (GameFlow.Step s : a.getFlow().getSteps()) {
                var m = new java.util.LinkedHashMap<String, Object>();
                m.put("radius", s.radius);
                m.put("waitSeconds", s.waitSeconds);
                m.put("shrinkSeconds", s.shrinkSeconds);
                m.put("final", s.isFinal);
                if (s.graceSeconds != null) m.put("graceSeconds", s.graceSeconds);
                steps.add(m);
            }
            y.set("flow.steps", steps);
        }
        // Loot
        var lt = new java.util.LinkedHashMap<String,Object>();
        for (var t : a.getLoot().tiers.values()) {
            var tm = new java.util.LinkedHashMap<String,Object>();
            tm.put("weight", t.weight);
            var items = new java.util.ArrayList<java.util.Map<String,Object>>();
            for (var it : t.items) { var im=new java.util.LinkedHashMap<String,Object>(); im.put("material", it.material.name()); im.put("weight", it.weight); items.add(im);} tm.put("items", items);
            lt.put(t.name, tm);
        }
        y.set("loot.tiers", lt);
        var lp = new java.util.LinkedHashMap<String,Object>();
        for (var p : a.getLoot().profiles.values()) { lp.put(p.name, new java.util.LinkedHashMap<>(p.tiers)); }
        y.set("loot.profiles", lp);
        var lc = new java.util.ArrayList<java.util.Map<String,Object>>();
        for (var e : a.getLoot().chestBindings.entrySet()) { var cm=asMap(e.getKey()); cm.put("profile", e.getValue()); lc.add(cm);} y.set("loot.chests", lc);
        // Airdrop
        var at = new java.util.LinkedHashMap<String,Object>();
        for (var t : a.getAirdrop().tiers.values()) {
            var tm = new java.util.LinkedHashMap<String,Object>();
            tm.put("weight", t.weight);
            var items = new java.util.ArrayList<java.util.Map<String,Object>>();
            for (var it : t.items) { var im=new java.util.LinkedHashMap<String,Object>(); im.put("material", it.material.name()); im.put("weight", it.weight); items.add(im);} tm.put("items", items);
            at.put(t.name, tm);
        }
        y.set("airdrop.tiers", at);
        var ap = new java.util.LinkedHashMap<String,Object>();
        for (var p : a.getAirdrop().profiles.values()) { ap.put(p.name, new java.util.LinkedHashMap<>(p.tiers)); }
        y.set("airdrop.profiles", ap);
        var al = new java.util.ArrayList<java.util.Map<String,Object>>();
        for (var loc : a.getAirdrop().locations) { var m=asMap(loc.loc); m.put("profile", loc.profile); al.add(m);} y.set("airdrop.locations", al);
        y.set("airdrop.enabled", a.getAirdrop().enabled);
        y.set("airdrop.intervalSeconds", a.getAirdrop().intervalSeconds);
        y.set("airdrop.dropHeight", a.getAirdrop().dropHeight);
        y.set("airdrop.speed", a.getAirdrop().speed);
        y.set("airdrop.hologram", a.getAirdrop().hologram);
        // Signs
        y.set("signs.join", a.getJoinSigns().stream().map(PersistenceService::asMap).toList());
        y.set("signs.leave", a.getLeaveSigns().stream().map(PersistenceService::asMap).toList());
        y.set("signs.spectate", a.getSpectateSigns().stream().map(PersistenceService::asMap).toList());
        return y;
    }

    // Take a thread-safe snapshot on the main thread, then write on async threads.
    public java.util.Map<String, YamlConfiguration> snapshotAll(ArenaRegistry registry) {
        java.util.Map<String, YamlConfiguration> out = new java.util.LinkedHashMap<>();
        for (Arena a : registry.all()) {
            out.put(a.getName(), serializeArena(a));
        }
        return out;
    }

    public void writeAllSnapshots(java.util.Map<String, YamlConfiguration> snapshots) {
        for (var e : snapshots.entrySet()) {
            File f = fileFor(e.getKey());
            try { e.getValue().save(f); } catch (IOException ex) { ex.printStackTrace(); }
        }
    }

    public void loadAll(ArenaRegistry registry) {
        File[] files = root.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (files == null) return;
        for (File f : files) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
            String name = f.getName().substring(0, f.getName().length() - 4);
            Arena a = registry.ensure(name);
            loadInto(a, y);
        }
    }

    public void loadInto(Arena arena, YamlConfiguration source) {
        applyArenaConfig(arena, source);
    }

    private void applyArenaConfig(Arena a, YamlConfiguration y) {
        a.setWorldName(y.getString("world", null));
        a.setEnabled(y.getBoolean("enabled", false));
        a.setLocked(y.getBoolean("locked", false));
        a.setMinPlayers(y.getInt("minPlayers", a.getMinPlayers()));
        a.setLobbyCountdownSeconds(y.getInt("lobbyCountdownSeconds", a.getLobbyCountdownSeconds()));
        a.setGraceSeconds(y.getInt("graceSeconds", a.getGraceSeconds()));
        a.setLobby(getLoc(y, "lobby"));
        a.setEnd(getLoc(y, "end"));
        a.setSpectatorSpawn(getLoc(y, "spectator"));
        a.setAutostart(y.getBoolean("autostart", a.isAutostart()));
        a.setMaxPlayers(y.getInt("maxPlayers", a.getMaxPlayers()));
        a.setHudScoreboard(y.getBoolean("hud.scoreboard", a.isHudScoreboard()));
        a.setHudActionbar(y.getBoolean("hud.actionbar", a.isHudActionbar()));
        a.setHudBossbar(y.getBoolean("hud.bossbar", a.isHudBossbar()));
        a.setPvpEnabled(y.getBoolean("rules.pvp", a.isPvpEnabled()));
        a.setFriendlyFireAllowed(y.getBoolean("rules.friendlyfire", a.isFriendlyFireAllowed()));
        a.setNaturalRegenEnabled(y.getBoolean("rules.natural-regen", a.isNaturalRegenEnabled()));
        a.setKeepInventory(y.getBoolean("rules.keep-inventory", a.isKeepInventory()));
        a.setFallDamageEnabled(y.getBoolean("rules.fall-damage", a.isFallDamageEnabled()));
        a.setHungerEnabled(y.getBoolean("rules.hunger", a.isHungerEnabled()));
        a.setBlockBreakAllowed(y.getBoolean("rules.block-break", a.isBlockBreakAllowed()));
        a.setBlockPlaceAllowed(y.getBoolean("rules.block-place", a.isBlockPlaceAllowed()));
        a.getBlockBreakWhitelist().clear();
        var whitelist = y.getStringList("rules.block-whitelist");
        for (String s : whitelist) {
            try { a.getBlockBreakWhitelist().add(org.bukkit.Material.valueOf(s)); } catch (IllegalArgumentException ignored) {}
        }
        a.getBlockBreakBlacklist().clear();
        var blacklist = y.getStringList("rules.block-blacklist");
        for (String s : blacklist) {
            try { a.getBlockBreakBlacklist().add(org.bukkit.Material.valueOf(s)); } catch (IllegalArgumentException ignored) {}
        }
        a.setSpectatorCanPickup(y.getBoolean("rules.spectator-pickup", a.isSpectatorCanPickup()));
        a.setSpectatorCanInteract(y.getBoolean("rules.spectator-interact", a.isSpectatorCanInteract()));
        a.setTeamsAllowed(y.getBoolean("rules.teams", a.isTeamsAllowed()));
        a.getSpawns().clear();
        var sp = y.getList("spawns");
        if (sp != null) for (Object o : sp) a.getSpawns().add(locFromMap((java.util.Map<?,?>) o));
        // Flow
        var center = y.getConfigurationSection("flow") != null ? y.getConfigurationSection("flow").getConfigurationSection("center") : null;
        if (center != null) a.getFlow().setCenter(getLoc(y, "flow.center"));
        a.getFlow().getSteps().clear();
        // centers list + randomize
        a.getFlow().getCenters().clear();
        var yc = y.getList("flow.centers"); if (yc != null) for (Object o : yc) a.getFlow().getCenters().add(locFromMap((java.util.Map<?,?>) o));
        a.getFlow().setCenterRandomize(y.getBoolean("flow.centerRandomize", a.getFlow().isCenterRandomize()));
        var st = y.getList("flow.steps");
        if (st != null) for (Object o : st) {
            var m = (java.util.Map<?,?>) o;
            double radius = toDouble(m.get("radius"), 100.0);
            int wait = toInt(m.get("waitSeconds"), 30);
            int shrink = toInt(m.get("shrinkSeconds"), 30);
            boolean fin = toBool(m.get("final"), false);
            var step = new GameFlow.Step(radius, wait, shrink, fin);
            if (m.containsKey("graceSeconds")) {
                step.graceSeconds = (int) toDouble(m.get("graceSeconds"), 0);
            }
            a.getFlow().getSteps().add(step);
        }
        // Loot
        a.getLoot().tiers.clear();
        var ylt = y.getConfigurationSection("loot.tiers");
        if (ylt != null) for (var n : ylt.getKeys(false)) { var sec=ylt.getConfigurationSection(n); var t=new dev.patric.battleroyale.core.loot.LootTier(n, sec.getInt("weight",1)); var itemList=sec.getMapList("items"); for (var obj : itemList) { try { var m=(java.util.Map<?,?>) obj; var mat=org.bukkit.Material.matchMaterial(String.valueOf(m.get("material"))); int w=(int) toDouble(m.get("weight"),1); if (mat!=null) t.items.add(new dev.patric.battleroyale.core.loot.LootItem(mat,w)); } catch (Exception ignored) {} } a.getLoot().tiers.put(n,t);}
        a.getLoot().profiles.clear();
        var ylp = y.getConfigurationSection("loot.profiles");
        if (ylp != null) for (var n: ylp.getKeys(false)) { var p=new dev.patric.battleroyale.core.loot.LootProfile(n); var m=ylp.getConfigurationSection(n).getValues(false); for (var e: m.entrySet()) p.tiers.put(e.getKey(), Integer.parseInt(String.valueOf(e.getValue()))); a.getLoot().profiles.put(n,p);}
        a.getLoot().chestBindings.clear();
        var ylc = y.getMapList("loot.chests"); if (ylc!=null) for (var obj: ylc) { var m=(java.util.Map<?,?>) obj; var loc=locFromMap(m); var prof=String.valueOf(m.get("profile")); if (loc!=null && prof!=null) a.getLoot().chestBindings.put(loc, prof);}
        // Airdrop
        a.getAirdrop().tiers.clear();
        var yat = y.getConfigurationSection("airdrop.tiers");
        if (yat != null) for (var n : yat.getKeys(false)) { var sec=yat.getConfigurationSection(n); var t=new dev.patric.battleroyale.core.loot.LootTier(n, sec.getInt("weight",1)); var itemList=sec.getMapList("items"); for (var obj : itemList) { try { var m=(java.util.Map<?,?>) obj; var mat=org.bukkit.Material.matchMaterial(String.valueOf(m.get("material"))); int w=(int) toDouble(m.get("weight"),1); if (mat!=null) t.items.add(new dev.patric.battleroyale.core.loot.LootItem(mat,w)); } catch (Exception ignored) {} } a.getAirdrop().tiers.put(n,t);}
        a.getAirdrop().profiles.clear();
        var yap = y.getConfigurationSection("airdrop.profiles"); if (yap != null) for (var n: yap.getKeys(false)) { var p=new dev.patric.battleroyale.core.loot.LootProfile(n); var m=yap.getConfigurationSection(n).getValues(false); for (var e: m.entrySet()) p.tiers.put(e.getKey(), Integer.parseInt(String.valueOf(e.getValue()))); a.getAirdrop().profiles.put(n,p);}
        a.getAirdrop().locations.clear();
        var yal = y.getMapList("airdrop.locations"); if (yal!=null) for (var obj: yal){ var m=(java.util.Map<?,?>) obj; var loc=locFromMap(m); var prof=String.valueOf(m.get("profile")); if (loc!=null && prof!=null){ var al=new dev.patric.battleroyale.core.Arena.AirdropLocation(); al.loc=loc; al.profile=prof; a.getAirdrop().locations.add(al);} }
        a.getAirdrop().enabled = y.getBoolean("airdrop.enabled", a.getAirdrop().enabled);
        a.getAirdrop().intervalSeconds = y.getInt("airdrop.intervalSeconds", a.getAirdrop().intervalSeconds);
        a.getAirdrop().dropHeight = y.getInt("airdrop.dropHeight", a.getAirdrop().dropHeight);
        a.getAirdrop().speed = y.getDouble("airdrop.speed", a.getAirdrop().speed);
        a.getAirdrop().hologram = y.getBoolean("airdrop.hologram", a.getAirdrop().hologram);
        // Signs
        a.getJoinSigns().clear(); a.getLeaveSigns().clear(); a.getSpectateSigns().clear();
        var j = y.getList("signs.join"); if (j!=null) for (Object o: j) a.getJoinSigns().add(locFromMap((java.util.Map<?,?>) o));
        var l = y.getList("signs.leave"); if (l!=null) for (Object o: l) a.getLeaveSigns().add(locFromMap((java.util.Map<?,?>) o));
        var s = y.getList("signs.spectate"); if (s!=null) for (Object o: s) a.getSpectateSigns().add(locFromMap((java.util.Map<?,?>) o));
    }

    public void deleteArenaFile(String name) {
        File f = fileFor(name);
        if (f.exists() && !f.delete()) {
            f.deleteOnExit();
        }
    }

    private File fileFor(String arenaName) { return new File(root, arenaName + ".yml"); }

    private java.util.Map<String,Object> teamsSnapshot(dev.patric.battleroyale.core.TeamService teams) {
        var out = new java.util.LinkedHashMap<String, Object>();
        try {
            var cls = dev.patric.battleroyale.core.TeamService.class;
            var mapField = cls.getDeclaredField("teamsByName"); mapField.setAccessible(true);
            var map = (java.util.Map<String, dev.patric.battleroyale.core.TeamService.Team>) mapField.get(teams);
            for (var e : map.entrySet()) {
                var t = e.getValue();
                var m = new java.util.LinkedHashMap<String,Object>();
                m.put("leader", t.leader.toString());
                m.put("friendlyFire", t.friendlyFire);
                var mems = new java.util.ArrayList<String>();
                for (var id : t.members) mems.add(id.toString());
                m.put("members", mems);
                out.put(t.name, m);
            }
        } catch (Exception ignored) {}
        return out;
    }

    private static void setLoc(YamlConfiguration y, String path, Location l) { if (l != null) y.set(path, asMap(l)); }

    private static Location getLoc(YamlConfiguration y, String path) {
        var sec = y.getConfigurationSection(path); if (sec == null) return null;
        String world = sec.getString("world"); var w = Bukkit.getWorld(world); if (w == null) return null;
        double x = sec.getDouble("x"), yv = sec.getDouble("y"), z = sec.getDouble("z");
        float yaw = (float) sec.getDouble("yaw", 0), pitch = (float) sec.getDouble("pitch", 0);
        return new Location(w, x, yv, z, yaw, pitch);
    }

    private static java.util.Map<String,Object> asMap(Location l) {
        var m = new java.util.LinkedHashMap<String,Object>();
        m.put("world", l.getWorld().getName());
        m.put("x", l.getX()); m.put("y", l.getY()); m.put("z", l.getZ());
        m.put("yaw", l.getYaw()); m.put("pitch", l.getPitch());
        return m;
    }

    private static Location locFromMap(java.util.Map<?,?> m) {
        String world = String.valueOf(m.get("world")); var w = Bukkit.getWorld(world); if (w == null) return null;
        double x = toDouble(m.get("x"), 0), y = toDouble(m.get("y"), 0), z = toDouble(m.get("z"), 0);
        float yaw = (float) toDouble(m.get("yaw"), 0), pitch = (float) toDouble(m.get("pitch"), 0);
        return new Location(w, x, y, z, yaw, pitch);
    }

    private static double toDouble(Object o, double def) { try { return o instanceof Number n ? n.doubleValue() : Double.parseDouble(String.valueOf(o)); } catch (Exception e) { return def; } }
    private static int toInt(Object o, int def) { try { return o instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return def; } }
    private static boolean toBool(Object o, boolean def) { try { return o instanceof Boolean b ? b : Boolean.parseBoolean(String.valueOf(o)); } catch (Exception e) { return def; } }
}
