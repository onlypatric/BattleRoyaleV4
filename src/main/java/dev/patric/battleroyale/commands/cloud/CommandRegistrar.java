package dev.patric.battleroyale.commands.cloud;

import cloud.commandframework.Command;
import cloud.commandframework.arguments.standard.IntegerArgument;
import cloud.commandframework.arguments.standard.StringArgument;
import cloud.commandframework.context.CommandContext;
import cloud.commandframework.execution.CommandExecutionCoordinator;
import cloud.commandframework.paper.PaperCommandManager;
import dev.patric.battleroyale.BattleRoyalePlugin;
import dev.patric.battleroyale.core.Arena;
import dev.patric.battleroyale.core.ArenaRegistry;
import dev.patric.battleroyale.core.MatchService;
import dev.patric.battleroyale.core.ScoreboardService;
import dev.patric.battleroyale.persistence.PersistenceService;
import dev.patric.battleroyale.i18n.MessageService;
import dev.patric.battleroyale.core.loot.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.inventory.ItemStack;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.function.Consumer;

public class CommandRegistrar {
    private final BattleRoyalePlugin plugin;
    private final ArenaRegistry registry;
    private final MatchService matchService;
    private final PersistenceService persistence;
    private final dev.patric.battleroyale.core.StatsService stats;
    private final MessageService msg;
    private final ScoreboardService scoreboard;

    private dev.patric.battleroyale.core.TeamService teams;
    private final java.util.Map<String, String> selectedArena = new java.util.HashMap<>();
    private final java.util.Map<String, PendingArenaAction> pendingArenaActions = new java.util.HashMap<>();

    public CommandRegistrar(BattleRoyalePlugin plugin, ArenaRegistry registry, MatchService matchService, PersistenceService persistence, dev.patric.battleroyale.core.StatsService stats, MessageService msg, ScoreboardService scoreboard) {
        this.plugin = plugin;
        this.registry = registry;
        this.matchService = matchService;
        this.persistence = persistence;
        this.stats = stats;
        this.msg = msg;
        this.scoreboard = scoreboard;
    }

    public CommandRegistrar withTeams(dev.patric.battleroyale.core.TeamService teams) {
        this.teams = teams; return this;
    }

    public void register() {
        PaperCommandManager<CommandSender> mgr;
        try {
            mgr = new PaperCommandManager<>(plugin, CommandExecutionCoordinator.simpleCoordinator(), Function.identity(), Function.identity());
        } catch (Exception e) {
            plugin.getLogger().severe("Failed to initialize command manager: " + e.getMessage());
            return;
        }

        // Enable Brigadier + async completions when available
        try { mgr.registerBrigadier(); } catch (Throwable ignore) {}
        try { mgr.registerAsynchronousCompletions(); } catch (Throwable ignore) {}

        var root = mgr.commandBuilder("hg", "br", "hungergames");

        // /hg help
        mgr.command(root.literal("help").handler(ctx -> sendHelp(ctx.getSender())));
        mgr.command(root.literal("help").literal("team").handler(ctx -> sendTeamHelp(ctx.getSender())));

        // /hg version
        mgr.command(root.literal("version").handler(ctx -> msg.send(ctx.getSender(), "version_info", java.util.Map.of("version", plugin.getDescription().getFullName()))));

        // /hg list
        mgr.command(root.literal("list").handler(ctx -> {
            if (registry.all().isEmpty()) { msg.send(ctx.getSender(), "no_arenas"); return; }
            for (Arena a : registry.all()) {
                String status = (a.isEnabled() ? "enabled" : "disabled") + (a.isLocked() ? ", locked" : "");
                msg.send(ctx.getSender(), "status_all_line", java.util.Map.of(
                        "name", a.getName(),
                        "status", status,
                        "players", String.valueOf(a.getPlayers().size())
                ));
            }
        }));

        // /hg status all
        mgr.command(root.literal("status").literal("all").handler(ctx -> {
            msg.send(ctx.getSender(), "status_all_header");
            if (registry.all().isEmpty()) { msg.send(ctx.getSender(), "no_arenas"); return; }
            for (Arena a : registry.all()) {
                String status = (a.isEnabled() ? "enabled" : "disabled") + (a.isLocked() ? ", locked" : "");
                msg.send(ctx.getSender(), "status_all_line", java.util.Map.of(
                        "name", a.getName(),
                        "status", status,
                        "players", String.valueOf(a.getPlayers().size())
                ));
            }
        }));

        // /hg status <arena>
        mgr.command(root.literal("status").argument(StringArgument.<CommandSender>builder("arena").withSuggestionsProvider((c, s) -> arenaNames()))
                .handler(ctx -> {
                    var a = resolveArena(ctx.get("arena")); if (a == null) { msg.send(ctx.getSender(), "arena_not_found"); return; }
                    showStatus(ctx.getSender(), a);
                }));

        // /hg who (current arena) if sender is in one
        mgr.command(root.literal("who").handler(ctx -> {
            if (!(ctx.getSender() instanceof Player p)) { msg.send(ctx.getSender(), "players_only"); return; }
            Arena current = null;
            for (Arena a : registry.all()) {
                if (a.getPlayers().contains(p.getUniqueId()) || a.getSpectators().contains(p.getUniqueId())) { current = a; break; }
            }
            if (current == null) { msg.send(ctx.getSender(), "arena_not_found"); return; }
            java.util.function.Function<java.util.UUID,String> name = id -> { var pl=org.bukkit.Bukkit.getPlayer(id); return pl!=null?pl.getName():id.toString().substring(0,8); };
            var players = current.getPlayers().stream().map(name).sorted().toList();
            var specs = current.getSpectators().stream().map(name).sorted().toList();
            msg.send(ctx.getSender(), "who_header", java.util.Map.of("name", current.getName()));
            ctx.getSender().sendMessage(msg.format("who_players", java.util.Map.of("count", String.valueOf(players.size()), "list", String.join(", ", players))));
            ctx.getSender().sendMessage(msg.format("who_spectators", java.util.Map.of("count", String.valueOf(specs.size()), "list", String.join(", ", specs))));
        }));

        // /hg who <arena>
        mgr.command(root.literal("who").argument(StringArgument.<CommandSender>builder("arena").withSuggestionsProvider((c, s) -> arenaNames()))
                .handler(ctx -> {
                    var a = resolveArena(ctx.get("arena")); if (a == null) { msg.send(ctx.getSender(), "arena_not_found"); return; }
                    java.util.function.Function<java.util.UUID,String> name = id -> { var pl=org.bukkit.Bukkit.getPlayer(id); return pl!=null?pl.getName():id.toString().substring(0,8); };
                    var players = a.getPlayers().stream().map(name).sorted().toList();
                    var specs = a.getSpectators().stream().map(name).sorted().toList();
                    msg.send(ctx.getSender(), "who_header", java.util.Map.of("name", a.getName()));
                    ctx.getSender().sendMessage(msg.format("who_players", java.util.Map.of("count", String.valueOf(players.size()), "list", String.join(", ", players))));
                    ctx.getSender().sendMessage(msg.format("who_spectators", java.util.Map.of("count", String.valueOf(specs.size()), "list", String.join(", ", specs))));
                }));

        // /hg join <arena>
        mgr.command(root.literal("join").argument(StringArgument.<CommandSender>builder("arena").withSuggestionsProvider((c, s) -> arenaNames()))
                .handler(ctx -> {
                    if (!(ctx.getSender() instanceof Player p)) { msg.send(ctx.getSender(), "players_only"); return; }
                    var a = registry.ensure(ctx.get("arena"));
                    if (!a.isEnabled()) { msg.send(p, "not_enabled"); return; }
                    if (a.isLocked()) { msg.send(p, "locked"); return; }
                    if (a.getPlayers().size() >= a.getMaxPlayers()) { msg.send(p, "arena_full"); return; }
                    if (!a.isTeamsAllowed() && teams != null && teams.ofPlayer(p.getUniqueId()).isPresent()) {
                        msg.send(p, "arena_teams_disabled");
                        return;
                    }
                    a.getPlayers().add(p.getUniqueId());
                    if (a.getLobby() != null) p.teleport(a.getLobby());
                    msg.send(p, "join_success", java.util.Map.of("name", a.getName()));
                    // Hide existing spectators from this player
                    dev.patric.battleroyale.util.Visibility.hideAllSpectatorsForPlayer(plugin, a, p);
                    // Give lobby hotbar
                    dev.patric.battleroyale.ui.HotbarGui.giveLobby(a, p, msg);
                    if (teams != null) {
                        teams.ofPlayer(p.getUniqueId()).ifPresent(t -> msg.send(p, "team_queue_info", java.util.Map.of("team", t.name)));
                    }
                    // Autostart
                    matchService.onPlayerJoin(a);
                }));

        // /hg leave
        mgr.command(root.literal("leave").handler(ctx -> {
            if (!(ctx.getSender() instanceof Player p)) { msg.send(ctx.getSender(), "players_only"); return; }
            boolean removed = false;
            for (Arena a : registry.all()) {
                boolean wasSpectator = a.getSpectators().remove(p.getUniqueId());
                if (a.getPlayers().remove(p.getUniqueId()) || wasSpectator) {
                    removed = true;
                    if (a.getEnd() != null) p.teleport(a.getEnd());
                    // Ensure flight is disabled when leaving, especially from spectate
                    p.setAllowFlight(false);
                    p.setFlying(false);
                    matchService.detachHud(p.getUniqueId());
                    break;
                }
            }
            if (removed) msg.send(p, "leave_success"); else msg.send(p, "leave_none");
        }));

        mgr.command(root.literal("hud").handler(ctx -> {
            if (!(ctx.getSender() instanceof Player p)) { msg.send(ctx.getSender(), "players_only"); return; }
            dev.patric.battleroyale.ui.HotbarGui.openHudMenu(msg, scoreboard, p);
        }));

        // Admin-only helpers
        var admin = root.permission("hg.admin");

        // /hg save
        mgr.command(admin.literal("save").handler(ctx -> {
            var fut = plugin.getServer().getScheduler().callSyncMethod(plugin, () -> persistence.snapshotAll(registry));
            plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
                try { persistence.writeAllSnapshots(fut.get()); } catch (Exception ignored) {}
            });
            msg.send(ctx.getSender(), "saved_all");
        }));

        // /hg reload (stops matches, reloads arenas YAML)
        mgr.command(admin.literal("reload").handler(ctx -> {
            // Stop any running matches and clear registry
            for (Arena a : registry.all()) { matchService.stop(a); }
            registry.clear();
            persistence.loadAll(registry);
            msg.send(ctx.getSender(), "reloaded");
        }));

        // /hg reloadmessages
        mgr.command(admin.literal("reloadmessages").handler(ctx -> {
            msg.reload();
            msg.send(ctx.getSender(), "messages_reloaded");
        }));

        // /hg start|stop|restart <arena>
        for (String sub : List.of("start","stop","restart")) {
            mgr.command(admin.literal(sub).argument(StringArgument.<CommandSender>builder("arena").withSuggestionsProvider((c, s) -> arenaNames()))
                    .handler(ctx -> {
                        var a = resolveArena(ctx.get("arena")); if (a == null) { msg.send(ctx.getSender(), "arena_not_found"); return; }
                        switch (sub) {
                            case "start" -> matchService.start(a, false);
                            case "stop" -> matchService.stop(a);
                            case "restart" -> { matchService.stop(a); matchService.start(a, true); }
                        }
                    }));
        }

        // /hg pause|resume|skipstep <arena>
        mgr.command(admin.literal("pause").argument(StringArgument.<CommandSender>builder("arena").withSuggestionsProvider((c, s) -> arenaNames()))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); if (a==null){ msg.send(ctx.getSender(), "arena_not_found"); return; } matchService.pause(a); }));
        mgr.command(admin.literal("resume").argument(StringArgument.<CommandSender>builder("arena").withSuggestionsProvider((c, s) -> arenaNames()))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); if (a==null){ msg.send(ctx.getSender(), "arena_not_found"); return; } matchService.resume(a); }));
        mgr.command(admin.literal("skipstep").argument(StringArgument.<CommandSender>builder("arena").withSuggestionsProvider((c, s) -> arenaNames()))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); if (a==null){ msg.send(ctx.getSender(), "arena_not_found"); return; } matchService.skipStep(a); }));

        // /hg arena list|create|info
        mgr.command(admin.literal("arena").literal("list").handler(ctx -> {
            if (registry.all().isEmpty()) { msg.send(ctx.getSender(), "no_arenas"); return; }
            for (Arena a : registry.all()) showArenaSummary(ctx.getSender(), a);
        }));
        mgr.command(admin.literal("arena").literal("select").argument(StringArgument.<CommandSender>builder("name").withSuggestionsProvider((c, s) -> arenaNames()))
                .handler(ctx -> {
                    var a = resolveArena(ctx.get("name"));
                    if (a == null) { msg.send(ctx.getSender(), "arena_not_found"); return; }
                    setSelectedArena(ctx.getSender(), a);
                    msg.send(ctx.getSender(), "arena_select_set", java.util.Map.of("name", a.getName()));
                }));
        mgr.command(admin.literal("arena").literal("context").handler(ctx -> {
            var selected = getSelectedArena(ctx.getSender());
            if (selected == null) {
                msg.send(ctx.getSender(), "arena_select_none");
            } else {
                msg.send(ctx.getSender(), "arena_select_show", java.util.Map.of("name", selected.getName()));
            }
        }));
        mgr.command(admin.literal("arena").literal("delete").argument(StringArgument.of("name"))
                .handler(this::handleArenaDelete));
        mgr.command(admin.literal("arena").literal("create")
                .argument(StringArgument.of("name"))
                .argument(StringArgument.<CommandSender>builder("flag").asOptional().withSuggestionsProvider((c, s) -> List.of("--force")))
                .handler(ctx -> {
                    String name = ctx.get("name");
                    String flag = ctx.contains("flag") ? ctx.get("flag") : null;
                    boolean force = flag != null && flag.equalsIgnoreCase("--force");
                    var existing = registry.get(name);
                    if (existing.isPresent() && !force) {
                        msg.send(ctx.getSender(), "arena_exists", java.util.Map.of("name", name));
                        return;
                    }
                    Arena a = existing.orElseGet(() -> registry.ensure(name));
                    msg.send(ctx.getSender(), "arena_created", java.util.Map.of("name", a.getName()));
                    setSelectedArena(ctx.getSender(), a);
                    persistence.saveArena(a);
                    showArenaSummary(ctx.getSender(), a);
                }));
        mgr.command(admin.literal("arena").literal("info").argument(StringArgument.<CommandSender>builder("name").withSuggestionsProvider((c, s) -> arenaNames()))
                .handler(ctx -> { var a = resolveArena(ctx.get("name")); if (a != null) showStatus(ctx.getSender(), a); }));
        mgr.command(admin.literal("arena").literal("rename").argument(StringArgument.of("from")).argument(StringArgument.of("to"))
                .handler(this::handleArenaRename));
        mgr.command(admin.literal("arena").literal("clone").argument(StringArgument.of("source")).argument(StringArgument.of("target"))
                .handler(this::handleArenaClone));
        mgr.command(admin.literal("arena").literal("confirm").argument(StringArgument.of("token"))
                .handler(this::handleArenaConfirm));

        // /hg <arena> ... (enable/disable/lock/unlock/validate/tp/setworld/setlobby/setend/setspectator/spawn/flow)
        var scoped = admin.argument(StringArgument.<CommandSender>builder("arena").asOptional().withSuggestionsProvider((c, s) -> arenaNames()));

        mgr.command(scoped.literal("enable").handler(ctx -> { var a = requireArena(ctx); if (a==null) return; a.setEnabled(true); msg.send(ctx.getSender(), "arena_enabled", java.util.Map.of("name", a.getName())); persistence.saveArena(a);}));
        mgr.command(scoped.literal("disable").handler(ctx -> { var a = requireArena(ctx); if (a==null) return; a.setEnabled(false); msg.send(ctx.getSender(), "arena_disabled", java.util.Map.of("name", a.getName())); persistence.saveArena(a);}));
        // Queue control (open/close) and legacy lock/unlock
        mgr.command(scoped.literal("queue").literal("open").handler(ctx -> { var a = requireArena(ctx); if (a==null) return; a.setLocked(false); msg.send(ctx.getSender(), "queue_opened"); persistence.saveArena(a);}));
        mgr.command(scoped.literal("queue").literal("close").handler(ctx -> { var a = requireArena(ctx); if (a==null) return; a.setLocked(true); msg.send(ctx.getSender(), "queue_closed"); persistence.saveArena(a);}));
        mgr.command(scoped.literal("lock").handler(ctx -> { var a = requireArena(ctx); if (a==null) return; a.setLocked(true); msg.send(ctx.getSender(), "queue_closed"); persistence.saveArena(a);}));
        mgr.command(scoped.literal("unlock").handler(ctx -> { var a = requireArena(ctx); if (a==null) return; a.setLocked(false); msg.send(ctx.getSender(), "queue_opened"); persistence.saveArena(a);}));

        mgr.command(scoped.literal("validate").handler(ctx -> { var a = requireArena(ctx); if (a==null) return;
            var issues = new java.util.ArrayList<String>();
            if (a.getWorldName()==null) issues.add("world not set");
            if (a.getLobby()==null) issues.add("lobby not set");
            if (a.getEnd()==null) issues.add("end not set");
            if (a.getSpectatorSpawn()==null) issues.add("spectator not set");
            if (a.getSpawns().isEmpty()) issues.add("no spawns");
            // flow
            if (a.getFlow().getCenter()==null) issues.add("flow center not set");
            if (a.getFlow().getSteps().isEmpty()) issues.add("no flow steps");
            // loot
            a.getLoot().profiles.forEach((name, p) -> {
                p.tiers.keySet().forEach(tn -> { if (!a.getLoot().tiers.containsKey(tn)) issues.add("loot profile "+name+" missing tier "+tn); });
            });
            // airdrop
            if (a.getAirdrop().enabled) {
                if (a.getAirdrop().locations.isEmpty()) issues.add("airdrop enabled but no locations");
                a.getAirdrop().profiles.forEach((name, p) -> {
                    p.tiers.keySet().forEach(tn -> { if (!a.getAirdrop().tiers.containsKey(tn)) issues.add("airdrop profile "+name+" missing tier "+tn); });
                });
            }
            if (issues.isEmpty()) msg.send(ctx.getSender(), "arena_validate_ok");
            else msg.send(ctx.getSender(), "arena_validate_issues", java.util.Map.of("issues", String.join(", ", issues)));
        }));

        mgr.command(scoped.literal("tp").literal("map").handler(ctx -> teleportTo(ctx, "map")));
        mgr.command(scoped.literal("tp").literal("lobby").handler(ctx -> teleportTo(ctx, "lobby")));
        mgr.command(scoped.literal("tp").literal("end").handler(ctx -> teleportTo(ctx, "end")));

        mgr.command(scoped.literal("setworld").handler(ctx -> {
            if (!(ctx.getSender() instanceof Player p)) { msg.send(ctx.getSender(), "players_only"); return; }
            var a = requireArena(ctx); if (a==null) return;
            a.setWorldName(p.getWorld().getName());
            msg.send(ctx.getSender(), "world_set", java.util.Map.of("world", p.getWorld().getName()));
            persistence.saveArena(a);
        }));
        mgr.command(scoped.literal("setlobby").handler(ctx -> setLoc(ctx, "lobby")));
        mgr.command(scoped.literal("setend").handler(ctx -> setLoc(ctx, "end")));
        mgr.command(scoped.literal("setspectator").handler(ctx -> setLoc(ctx, "spectator")));

        // Sign bindings
        mgr.command(scoped.literal("joinsign").handler(ctx -> { var a=requireArena(ctx); if (a==null) return; var p=asPlayer(ctx.getSender()); if (p==null) return; var b=p.getTargetBlockExact(6); if (b==null || !isSign(b.getType())) { msg.send(p, "sign_look"); return; } a.getJoinSigns().add(b.getLocation()); msg.send(p, "sign_join_bound"); persistence.saveArena(a);}));
        mgr.command(scoped.literal("leavesign").handler(ctx -> { var a=requireArena(ctx); if (a==null) return; var p=asPlayer(ctx.getSender()); if (p==null) return; var b=p.getTargetBlockExact(6); if (b==null || !isSign(b.getType())) { msg.send(p, "sign_look"); return; } a.getLeaveSigns().add(b.getLocation()); msg.send(p, "sign_leave_bound"); persistence.saveArena(a);}));
        mgr.command(scoped.literal("spectatesign").handler(ctx -> { var a=requireArena(ctx); if (a==null) return; var p=asPlayer(ctx.getSender()); if (p==null) return; var b=p.getTargetBlockExact(6); if (b==null || !isSign(b.getType())) { msg.send(p, "sign_look"); return; } a.getSpectateSigns().add(b.getLocation()); msg.send(p, "sign_spectate_bound"); persistence.saveArena(a);}));
        mgr.command(scoped.literal("clearsigns").handler(ctx -> { var a=requireArena(ctx); if (a==null) return; a.getJoinSigns().clear(); a.getLeaveSigns().clear(); a.getSpectateSigns().clear(); msg.send(ctx.getSender(), "signs_cleared"); persistence.saveArena(a);}));
        mgr.command(scoped.literal("unsign").handler(ctx -> { var a=requireArena(ctx); if (a==null) return; var p=asPlayer(ctx.getSender()); if (p==null) return; var b=p.getTargetBlockExact(6); if (b==null || !isSign(b.getType())) { msg.send(p, "sign_look"); return; } a.getJoinSigns().remove(b.getLocation()); a.getLeaveSigns().remove(b.getLocation()); a.getSpectateSigns().remove(b.getLocation()); msg.send(p, "sign_unbound"); persistence.saveArena(a);}));

        // Config toggles
        var config = scoped.literal("config");
        mgr.command(config.literal("show").handler(ctx -> {
            var a = resolveArena(ctx.get("arena"));
            if (a == null) { msg.send(ctx.getSender(), "arena_not_found"); return; }
            msg.send(ctx.getSender(), "config_rules_header", java.util.Map.of("name", a.getName()));
            sendConfigRule(ctx.getSender(), "pvp", a.isPvpEnabled());
            sendConfigRule(ctx.getSender(), "friendlyfire", a.isFriendlyFireAllowed());
            sendConfigRule(ctx.getSender(), "natural_regen", a.isNaturalRegenEnabled());
            sendConfigRule(ctx.getSender(), "keep_inventory", a.isKeepInventory());
            sendConfigRule(ctx.getSender(), "fall_damage", a.isFallDamageEnabled());
            sendConfigRule(ctx.getSender(), "hunger", a.isHungerEnabled());
            sendConfigRule(ctx.getSender(), "block_break", a.isBlockBreakAllowed());
            sendConfigRule(ctx.getSender(), "block_place", a.isBlockPlaceAllowed());
            msg.send(ctx.getSender(), "config_rule_block_whitelist", java.util.Map.of("value", a.getBlockBreakWhitelist().isEmpty()?"-":a.getBlockBreakWhitelist().stream().map(Enum::name).sorted().reduce((l,r)->l+", "+r).orElse("-")));
            msg.send(ctx.getSender(), "config_rule_block_blacklist", java.util.Map.of("value", a.getBlockBreakBlacklist().isEmpty()?"-":a.getBlockBreakBlacklist().stream().map(Enum::name).sorted().reduce((l,r)->l+", "+r).orElse("-")));
            sendConfigRule(ctx.getSender(), "spectator_pickup", a.isSpectatorCanPickup());
            sendConfigRule(ctx.getSender(), "spectator_interact", a.isSpectatorCanInteract());
            sendConfigRule(ctx.getSender(), "teams", a.isTeamsAllowed());
        }));
        mgr.command(config.literal("set")
                .argument(StringArgument.<CommandSender>builder("key").withSuggestionsProvider((c,s)-> java.util.List.of("pvp","friendlyfire","natural-regen","keep-inventory","fall-damage","hunger","block-break","block-place","spectator-pickup","spectator-interact","teams")))
                .argument(StringArgument.of("value"))
                .handler(ctx -> {
                    var a = resolveArena(ctx.get("arena")); if (a==null) { msg.send(ctx.getSender(), "arena_not_found"); return; }
                    String key = ((String)ctx.get("key")).toLowerCase(Locale.ROOT);
                    boolean val = isOn(ctx.get("value"));
                    switch (key) {
                        case "pvp" -> a.setPvpEnabled(val);
                        case "friendlyfire" -> a.setFriendlyFireAllowed(val);
                        case "natural-regen" -> a.setNaturalRegenEnabled(val);
                        case "keep-inventory" -> a.setKeepInventory(val);
                        case "fall-damage" -> a.setFallDamageEnabled(val);
                        case "hunger" -> a.setHungerEnabled(val);
                        case "block-break" -> a.setBlockBreakAllowed(val);
                        case "block-place" -> a.setBlockPlaceAllowed(val);
                        case "spectator-pickup" -> a.setSpectatorCanPickup(val);
                        case "spectator-interact" -> a.setSpectatorCanInteract(val);
                        case "teams" -> a.setTeamsAllowed(val);
                        default -> { msg.send(ctx.getSender(), "config_rule_unknown", java.util.Map.of("key", key)); return; }
                    }
                    msg.send(ctx.getSender(), "config_rule_set", java.util.Map.of("key", key, "value", flag(val)));
                    persistence.saveArena(a);
                }));

        registerBlockListCommands(mgr, config.literal("blockwhitelist"), true);
        registerBlockListCommands(mgr, config.literal("blockblacklist"), false);

        var advanced = config.literal("advanced");
        var advSpectator = advanced.literal("spectator");
        mgr.command(advSpectator.literal("pickup").argument(StringArgument.of("onoff")).handler(ctx -> {
            var a = resolveArena(ctx.get("arena")); if (a==null) return;
            boolean val = isOn(ctx.get("onoff"));
            a.setSpectatorCanPickup(val);
            msg.send(ctx.getSender(), "config_spectator_pickup_set", java.util.Map.of("value", flag(val)));
            persistence.saveArena(a);
        }));
        mgr.command(advSpectator.literal("interact").argument(StringArgument.of("onoff")).handler(ctx -> {
            var a = resolveArena(ctx.get("arena")); if (a==null) return;
            boolean val = isOn(ctx.get("onoff"));
            a.setSpectatorCanInteract(val);
            msg.send(ctx.getSender(), "config_spectator_interact_set", java.util.Map.of("value", flag(val)));
            persistence.saveArena(a);
        }));
        var advBlocks = advanced.literal("blocks");
        registerBlockListCommands(mgr, advBlocks.literal("whitelist"), true);
        registerBlockListCommands(mgr, advBlocks.literal("blacklist"), false);
        mgr.command(advanced.literal("validate").handler(ctx -> {
            var a = resolveArena(ctx.get("arena")); if (a==null) return;
            java.util.List<String> warnings = new java.util.ArrayList<>();
            if (!a.isBlockBreakAllowed() && a.getBlockBreakWhitelist().isEmpty()) {
                warnings.add("config_adv_issue_missing_whitelist");
            }
            if (a.isBlockBreakAllowed() && a.getBlockBreakBlacklist().isEmpty()) {
                warnings.add("config_adv_issue_missing_blacklist");
            }
            if (warnings.isEmpty()) {
                msg.send(ctx.getSender(), "config_adv_validate_ok");
            } else {
                msg.send(ctx.getSender(), "config_adv_validate_header");
                for (String key : warnings) msg.send(ctx.getSender(), key);
            }
        }));

        // Flow centers and steps
        var flow = scoped.literal("flow");
        mgr.command(flow.literal("center").literal("here").handler(ctx -> { if (!(ctx.getSender() instanceof Player p)) { msg.send(ctx.getSender(), "players_only"); return; } var a=resolveArena(ctx.get("arena")); a.getFlow().setCenter(p.getLocation()); msg.send(ctx.getSender(), "flow_center_set"); persistence.saveArena(a);}));
        mgr.command(flow.literal("center").literal("addhere").handler(ctx -> { if (!(ctx.getSender() instanceof Player p)) { msg.send(ctx.getSender(), "players_only"); return; } var a=resolveArena(ctx.get("arena")); a.getFlow().getCenters().add(p.getLocation()); msg.send(ctx.getSender(), "flow_center_set"); persistence.saveArena(a);}));
        mgr.command(flow.literal("center").literal("list").handler(ctx -> { var a=resolveArena(ctx.get("arena")); int i=1; for (var c : a.getFlow().getCenters()) sendLine(ctx.getSender(), "flow_center_line", java.util.Map.of(
                "index", String.valueOf(i++),
                "world", c.getWorld().getName(),
                "x", String.valueOf(c.getBlockX()),
                "y", String.valueOf(c.getBlockY()),
                "z", String.valueOf(c.getBlockZ())
        )); }));
        mgr.command(flow.literal("center").literal("remove").argument(IntegerArgument.of("index")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); int idx=ctx.get("index"); if (idx>=1 && idx<=a.getFlow().getCenters().size()) { a.getFlow().getCenters().remove(idx-1); ctx.getSender().sendMessage(msg.format("removed_center", java.util.Map.of("index", String.valueOf(idx)))); persistence.saveArena(a);} else ctx.getSender().sendMessage(msg.format("invalid_index", java.util.Map.of())); }));
        mgr.command(flow.literal("center").literal("clear").handler(ctx -> { var a=resolveArena(ctx.get("arena")); a.getFlow().getCenters().clear(); msg.send(ctx.getSender(), "centers_cleared"); persistence.saveArena(a);}));
        mgr.command(flow.literal("center").literal("randomize").argument(StringArgument.of("onoff")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); boolean on=isOn(ctx.get("onoff")); a.getFlow().setCenterRandomize(on); msg.send(ctx.getSender(), on?"center_randomize_on":"center_randomize_off"); persistence.saveArena(a);}));
        mgr.command(flow.literal("center").literal("choose").argument(IntegerArgument.of("index")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); int idx=ctx.get("index"); if (idx>=1 && idx<=a.getFlow().getCenters().size()) { a.getFlow().setCenter(a.getFlow().getCenters().get(idx-1)); msg.send(ctx.getSender(), "flow_center_set"); persistence.saveArena(a);} else ctx.getSender().sendMessage(msg.format("invalid_index", java.util.Map.of())); }));
        mgr.command(flow.literal("center").literal("preview").argument(IntegerArgument.of("index")).handler(ctx -> { if(!(ctx.getSender() instanceof Player p)){ msg.send(ctx.getSender(), "players_only"); return;} var a=resolveArena(ctx.get("arena")); int idx=ctx.get("index"); if (idx>=1 && idx<=a.getFlow().getCenters().size()) { p.teleport(a.getFlow().getCenters().get(idx-1)); } else p.sendMessage(msg.format("invalid_index", java.util.Map.of())); }));
        mgr.command(flow.literal("default").handler(ctx -> { if (!(ctx.getSender() instanceof Player p)) { msg.send(ctx.getSender(), "players_only"); return; } var a = resolveArena(ctx.get("arena")); var f=a.getFlow(); f.getSteps().clear(); f.setCenter(p.getLocation()); f.getSteps().add(new dev.patric.battleroyale.core.GameFlow.Step(200,30,30,false)); f.getSteps().add(new dev.patric.battleroyale.core.GameFlow.Step(120,45,30,false)); f.getSteps().add(new dev.patric.battleroyale.core.GameFlow.Step(60,60,30,false)); f.getSteps().add(new dev.patric.battleroyale.core.GameFlow.Step(20,60,0,true)); msg.send(ctx.getSender(), "flow_default"); persistence.saveArena(a);}));

        // Steps
        mgr.command(flow.literal("step").literal("list").handler(ctx -> {
            var a=resolveArena(ctx.get("arena"));
            int i=1;
            for (var s : a.getFlow().getSteps()) {
                String grace = s.graceSeconds == null ? "arena" : (s.graceSeconds + "s");
                sendLine(ctx.getSender(), "flow_step_line", java.util.Map.of(
                        "index", String.valueOf(i++),
                        "radius", String.valueOf(s.radius),
                        "wait", String.valueOf(s.waitSeconds),
                        "shrink", String.valueOf(s.shrinkSeconds),
                        "final", String.valueOf(s.isFinal),
                        "grace", grace
                ));
            }
        }));
        mgr.command(flow.literal("step").literal("add")
                .argument(IntegerArgument.of("radius"))
                .argument(IntegerArgument.of("wait"))
                .argument(IntegerArgument.of("shrink"))
                .argument(StringArgument.<CommandSender>builder("final").withSuggestionsProvider((c,s)->List.of("true","false","on","off")))
                .handler(ctx -> {
                    var a=resolveArena(ctx.get("arena"));
                    boolean fin=isOn(ctx.get("final"));
                    double radius = numberDouble(ctx.get("radius"));
                    int wait = numberInt(ctx.get("wait"));
                    int shrink = numberInt(ctx.get("shrink"));
                    a.getFlow().getSteps().add(new dev.patric.battleroyale.core.GameFlow.Step(radius, wait, shrink, fin));
                    msg.send(ctx.getSender(), "step_added");
                    persistence.saveArena(a);
                }));
        mgr.command(flow.literal("step").literal("insert")
                .argument(IntegerArgument.of("index"))
                .argument(IntegerArgument.of("radius"))
                .argument(IntegerArgument.of("wait"))
                .argument(IntegerArgument.of("shrink"))
                .argument(StringArgument.<CommandSender>builder("final").withSuggestionsProvider((c,s)->List.of("true","false","on","off")))
                .handler(ctx -> {
                    var a=resolveArena(ctx.get("arena"));
                    int idx=ctx.get("index");
                    boolean fin=isOn(ctx.get("final"));
                    if (idx<1||idx>a.getFlow().getSteps().size()+1){
                        ctx.getSender().sendMessage(msg.format("invalid_index", java.util.Map.of()));
                        return;
                    }
                    double radius = numberDouble(ctx.get("radius"));
                    int wait = numberInt(ctx.get("wait"));
                    int shrink = numberInt(ctx.get("shrink"));
                    a.getFlow().getSteps().add(idx-1, new dev.patric.battleroyale.core.GameFlow.Step(radius, wait, shrink, fin));
                    msg.send(ctx.getSender(), "step_inserted");
                    persistence.saveArena(a);
                }));
        mgr.command(flow.literal("step").literal("remove").argument(IntegerArgument.of("index")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); int idx=ctx.get("index"); if (idx<1||idx>a.getFlow().getSteps().size()){ ctx.getSender().sendMessage(msg.format("invalid_index", java.util.Map.of())); return;} a.getFlow().getSteps().remove(idx-1); msg.send(ctx.getSender(), "step_removed"); persistence.saveArena(a);}));
        mgr.command(flow.literal("step").literal("reorder").argument(IntegerArgument.of("index")).argument(IntegerArgument.of("newpos")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); int from=ctx.get("index"), to=ctx.get("newpos"); if (from<1||from>a.getFlow().getSteps().size()||to<1||to>a.getFlow().getSteps().size()){ ctx.getSender().sendMessage(msg.format("invalid_index", java.util.Map.of())); return;} var s=a.getFlow().getSteps().remove(from-1); a.getFlow().getSteps().add(to-1, s); msg.send(ctx.getSender(), "step_moved"); persistence.saveArena(a);}));
        mgr.command(flow.literal("step").literal("edit")
                .argument(IntegerArgument.of("index"))
                .argument(StringArgument.<CommandSender>builder("field").withSuggestionsProvider((c,s)->List.of("radius","wait","shrink","final")))
                .argument(StringArgument.of("value"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); int idx=ctx.get("index"); if (idx<1||idx>a.getFlow().getSteps().size()){ ctx.getSender().sendMessage(msg.format("invalid_index", java.util.Map.of())); return;} var s=a.getFlow().getSteps().get(idx-1); String f=ctx.get("field"); String v=ctx.get("value"); try{ switch(f.toLowerCase(Locale.ROOT)){ case "radius" -> s.radius=Double.parseDouble(v); case "wait" -> s.waitSeconds=Integer.parseInt(v); case "shrink" -> s.shrinkSeconds=Integer.parseInt(v); case "final" -> s.isFinal=isOn(v); default -> { ctx.getSender().sendMessage(msg.format("unknown_field", java.util.Map.of())); return; } } msg.send(ctx.getSender(), "step_updated"); persistence.saveArena(a);}catch(Exception ex){ ctx.getSender().sendMessage(msg.format("invalid_value", java.util.Map.of())); }}));
        mgr.command(flow.literal("step").literal("grace")
                .argument(IntegerArgument.of("index"))
                .argument(StringArgument.<CommandSender>builder("value").withSuggestionsProvider((c,s)->List.of("inherit","default","clear","off")))
                .handler(ctx -> {
                    var a=resolveArena(ctx.get("arena")); if (a==null) return;
                    int idx=ctx.get("index"); if (idx<1||idx>a.getFlow().getSteps().size()){ ctx.getSender().sendMessage(msg.format("invalid_index", java.util.Map.of())); return;}
                    var step=a.getFlow().getSteps().get(idx-1);
                    String value = ctx.get("value");
                    if (value.equalsIgnoreCase("inherit") || value.equalsIgnoreCase("default") || value.equalsIgnoreCase("off") || value.equalsIgnoreCase("clear")) {
                        step.graceSeconds = null;
                        msg.send(ctx.getSender(), "step_grace_cleared");
                    } else {
                        try {
                            int seconds = Integer.parseInt(value);
                            if (seconds < 0) throw new NumberFormatException("negative");
                            step.graceSeconds = seconds;
                            msg.send(ctx.getSender(), "step_grace_set", java.util.Map.of("seconds", String.valueOf(seconds)));
                        } catch (NumberFormatException ex) {
                            msg.send(ctx.getSender(), "invalid_value");
                            return;
                        }
                    }
                    persistence.saveArena(a);
                }));

        // Tuning: minplayers, countdown, grace
        mgr.command(scoped.literal("lobby").literal("minplayers").argument(IntegerArgument.<CommandSender>builder("value").withMin(1))
                .handler(ctx -> { var a = resolveArena(ctx.get("arena")); a.setMinPlayers(ctx.get("value")); msg.send(ctx.getSender(), "lobby_minplayers_set", java.util.Map.of("value", String.valueOf(a.getMinPlayers()))); persistence.saveArena(a);}));
        mgr.command(scoped.literal("lobby").literal("countdown").argument(IntegerArgument.<CommandSender>builder("seconds").withMin(5))
                .handler(ctx -> { var a = resolveArena(ctx.get("arena")); a.setLobbyCountdownSeconds(ctx.get("seconds")); msg.send(ctx.getSender(), "lobby_countdown_set", java.util.Map.of("seconds", String.valueOf(a.getLobbyCountdownSeconds()))); persistence.saveArena(a);}));
        mgr.command(scoped.literal("lobby").literal("maxplayers").argument(IntegerArgument.<CommandSender>builder("value").withMin(1))
                .handler(ctx -> { var a = resolveArena(ctx.get("arena")); a.setMaxPlayers(ctx.get("value")); msg.send(ctx.getSender(), "lobby_maxplayers_set", java.util.Map.of("value", String.valueOf(a.getMaxPlayers()))); persistence.saveArena(a);}));
        mgr.command(scoped.literal("grace").argument(IntegerArgument.<CommandSender>builder("seconds").withMin(0))
                .handler(ctx -> { var a = resolveArena(ctx.get("arena")); a.setGraceSeconds(ctx.get("seconds")); msg.send(ctx.getSender(), "lobby_grace_set", java.util.Map.of("seconds", String.valueOf(a.getGraceSeconds()))); persistence.saveArena(a);}));

        // Spawns
        mgr.command(scoped.literal("spawn").literal("add").handler(ctx -> { if (!(ctx.getSender() instanceof Player p)) { msg.send(ctx.getSender(), "players_only"); return; }
            var a = resolveArena(ctx.get("arena")); a.getSpawns().add(p.getLocation()); msg.send(ctx.getSender(), "spawn_added"); persistence.saveArena(a);}));
        mgr.command(scoped.literal("spawn").literal("list").handler(ctx -> { var a = resolveArena(ctx.get("arena")); int i=1; for (var l : a.getSpawns()) sendLine(ctx.getSender(), "spawn_line", java.util.Map.of(
                "index", String.valueOf(i++),
                "x", String.valueOf(l.getBlockX()),
                "y", String.valueOf(l.getBlockY()),
                "z", String.valueOf(l.getBlockZ())
        )); }));
        mgr.command(scoped.literal("spawn").literal("remove").argument(IntegerArgument.<CommandSender>builder("index").withMin(1))
                .handler(ctx -> { var a = resolveArena(ctx.get("arena")); int idx = ctx.get("index"); if (idx>=1 && idx<=a.getSpawns().size()) { a.getSpawns().remove(idx-1); msg.send(ctx.getSender(), "spawn_removed", java.util.Map.of("index", String.valueOf(idx))); persistence.saveArena(a);} else msg.send(ctx.getSender(), "invalid_index"); }));
        mgr.command(scoped.literal("spawn").literal("clear").handler(ctx -> { var a = resolveArena(ctx.get("arena")); a.getSpawns().clear(); msg.send(ctx.getSender(), "spawns_cleared"); persistence.saveArena(a);}));
        // HUD toggles
        mgr.command(scoped.literal("hud").literal("scoreboard").argument(StringArgument.of("onoff"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); boolean on = isOn(ctx.get("onoff")); a.setHudScoreboard(on); msg.send(ctx.getSender(), "hud_scoreboard_state", java.util.Map.of("state", on?"enabled":"disabled")); persistence.saveArena(a);}));
        mgr.command(scoped.literal("hud").literal("actionbar").argument(StringArgument.of("onoff"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); boolean on = isOn(ctx.get("onoff")); a.setHudActionbar(on); msg.send(ctx.getSender(), "hud_actionbar_state", java.util.Map.of("state", on?"enabled":"disabled")); persistence.saveArena(a);}));
        mgr.command(scoped.literal("hud").literal("bossbar").argument(StringArgument.of("onoff"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); boolean on = isOn(ctx.get("onoff")); a.setHudBossbar(on); msg.send(ctx.getSender(), "hud_bossbar_state", java.util.Map.of("state", on?"enabled":"disabled")); persistence.saveArena(a);}));

        // Autostart toggle
        mgr.command(scoped.literal("autostart").argument(StringArgument.of("onoff"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); boolean on = isOn(ctx.get("onoff")); a.setAutostart(on); msg.send(ctx.getSender(), "autostart_state", java.util.Map.of("state", on?"enabled":"disabled")); persistence.saveArena(a);}));

        // Broadcast & title
        mgr.command(scoped.literal("broadcast").argument(StringArgument.greedy("message"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); for (var id: a.getPlayers()) { var p=org.bukkit.Bukkit.getPlayer(id); if (p!=null) p.sendMessage(Component.text(ctx.get("message"), NamedTextColor.AQUA)); }}));
        mgr.command(scoped.literal("title").argument(StringArgument.greedy("message"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); String msg = ctx.get("message"); for (var id: a.getPlayers()) { var p=org.bukkit.Bukkit.getPlayer(id); if (p!=null) p.showTitle(net.kyori.adventure.title.Title.title(Component.text(msg), Component.empty())); }}));

        // Spectator controls
        mgr.command(root.literal("spectate").argument(StringArgument.<CommandSender>builder("arena").withSuggestionsProvider((c, s) -> arenaNames()))
                .handler(ctx -> { if (!(ctx.getSender() instanceof Player p)) { msg.send(ctx.getSender(), "players_only"); return; } var a=resolveArena(ctx.get("arena")); if (a==null) { msg.send(p, "arena_not_found"); return; } if (a.getPlayers().contains(p.getUniqueId())) { msg.send(p, "spectate_disallowed_playing"); return; } a.getSpectators().add(p.getUniqueId()); if (a.getSpectatorSpawn()!=null) p.teleport(a.getSpectatorSpawn()); p.setGameMode(org.bukkit.GameMode.ADVENTURE); p.setAllowFlight(true); p.setFlying(true); dev.patric.battleroyale.ui.HotbarGui.giveSpectator(a, p, msg); dev.patric.battleroyale.util.Visibility.hideSpectatorFromPlayers(plugin, a, p); scoreboard.updateSpectator(p, a); msg.send(p, "spectate_on"); }));
        mgr.command(root.literal("spectate").literal("off").handler(ctx -> { if (!(ctx.getSender() instanceof Player p)) { msg.send(ctx.getSender(), "players_only"); return; } for (var a: registry.all()) { if (a.getSpectators().remove(p.getUniqueId())) { dev.patric.battleroyale.util.Visibility.showSpectatorToPlayers(plugin, a, p); if (a.getEnd()!=null) p.teleport(a.getEnd()); p.setAllowFlight(false); p.setFlying(false); dev.patric.battleroyale.ui.HotbarGui.clear(p); matchService.detachHud(p.getUniqueId()); msg.send(p, "spectate_off"); return; } } msg.send(p, "spectate_none"); }));
        mgr.command(root.literal("spectate").literal("speed").argument(IntegerArgument.<CommandSender>builder("speed").withMin(1).withMax(5))
                .handler(ctx -> { if (!(ctx.getSender() instanceof Player p)) { msg.send(ctx.getSender(), "players_only"); return; } int s=ctx.get("speed"); p.setFlySpeed(Math.min(1f, Math.max(0.1f, s/10f))); msg.send(p, "spectate_speed_set", java.util.Map.of("speed", String.valueOf(s))); }));

        // /hg follow <player>: spectators follow target
        final java.util.Map<java.util.UUID, Integer> followTasks = new java.util.HashMap<>();
        mgr.command(root.literal("follow").argument(StringArgument.of("player")).handler(ctx -> {
            if (!(ctx.getSender() instanceof Player p)) { msg.send(ctx.getSender(), "players_only"); return; }
            Arena arenaRef = null; for (Arena a : registry.all()) { if (a.getSpectators().contains(p.getUniqueId())) { arenaRef = a; break; } }
            if (arenaRef == null) { msg.send(p, "follow_need_spectate"); return; }
            String tname = ctx.get("player"); Player target = Bukkit.getPlayer(tname); if (target == null || !target.isOnline()) { msg.send(p, "follow_target_missing"); return; }
            var old = followTasks.remove(p.getUniqueId()); if (old != null) Bukkit.getScheduler().cancelTask(old);
            final Arena finalArena = arenaRef; final Player finalTarget = target;
            int taskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () -> {
                if (!p.isOnline() || !finalTarget.isOnline()) { var t=followTasks.remove(p.getUniqueId()); if (t!=null) Bukkit.getScheduler().cancelTask(t); return; }
                if (!finalArena.getSpectators().contains(p.getUniqueId())) { var t=followTasks.remove(p.getUniqueId()); if (t!=null) Bukkit.getScheduler().cancelTask(t); return; }
                p.teleport(finalTarget.getLocation());
            }, 0L, 10L);
            followTasks.put(p.getUniqueId(), taskId);
            msg.send(p, "follow_started", java.util.Map.of("player", target.getName()));
        }));

        // Loot commands (tiers/items/profiles/chests)
        var loot = scoped.literal("loot");
        // tiers
        mgr.command(loot.literal("tier").literal("list").handler(ctx -> {
            var a=resolveArena(ctx.get("arena"));
            if (a.getLoot().tiers.isEmpty()) { msg.send(ctx.getSender(), "loot_tier_empty"); return; }
            for (var t : a.getLoot().tiers.values()) {
                msg.send(ctx.getSender(), "loot_tier_line", java.util.Map.of(
                        "tier", t.name,
                        "weight", String.valueOf(t.weight),
                        "items", String.valueOf(t.items.size())
                ));
            }
        }));
        mgr.command(loot.literal("tier").literal("add").argument(StringArgument.of("tier")).argument(IntegerArgument.optional("weight"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); String n=ctx.get("tier"); int w=ctx.getOrDefault("weight",1); a.getLoot().tiers.put(n,new LootTier(n,w)); msg.send(ctx.getSender(), "loot_tier_added", java.util.Map.of("tier", n, "weight", String.valueOf(w))); persistence.saveArena(a);}));
        mgr.command(loot.literal("tier").literal("remove").argument(StringArgument.of("tier")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); if (a.getLoot().tiers.remove(ctx.get("tier"))!=null) { msg.send(ctx.getSender(), "loot_tier_removed"); persistence.saveArena(a);} else msg.send(ctx.getSender(), "loot_tier_missing"); }));
        mgr.command(loot.literal("tier").literal("rename").argument(StringArgument.of("old")).argument(StringArgument.of("new"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var t=a.getLoot().tiers.remove(ctx.get("old")); if (t==null){msg.send(ctx.getSender(), "loot_tier_missing"); return;} t.name=ctx.get("new"); a.getLoot().tiers.put(t.name,t); msg.send(ctx.getSender(), "loot_tier_renamed", java.util.Map.of("tier", t.name)); persistence.saveArena(a);}));
        mgr.command(loot.literal("tier").literal("weight").argument(StringArgument.of("tier")).argument(IntegerArgument.of("weight"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var t=a.getLoot().tiers.get(ctx.get("tier")); if (t==null){msg.send(ctx.getSender(), "loot_tier_missing"); return;} t.weight=ctx.get("weight"); msg.send(ctx.getSender(), "loot_tier_weight_set", java.util.Map.of("tier", t.name, "weight", String.valueOf(t.weight))); persistence.saveArena(a);}));
        mgr.command(loot.literal("tier").literal("info").argument(StringArgument.of("tier")).handler(ctx -> {
            var a=resolveArena(ctx.get("arena")); var t=a.getLoot().tiers.get(ctx.get("tier")); if (t==null){msg.send(ctx.getSender(), "loot_tier_missing"); return;}
            msg.send(ctx.getSender(), "loot_tier_items_header", java.util.Map.of("tier", t.name));
            for (int i=0;i<t.items.size();i++){ var it=t.items.get(i); msg.send(ctx.getSender(), "loot_tier_item_line", java.util.Map.of("index", String.valueOf(i), "material", it.material.name(), "weight", String.valueOf(it.weight))); }
        }));
        mgr.command(loot.literal("tier").literal("clear").argument(StringArgument.of("tier")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); var t=a.getLoot().tiers.get(ctx.get("tier")); if (t!=null) { t.items.clear(); msg.send(ctx.getSender(), "loot_tier_cleared", java.util.Map.of("tier", t.name)); persistence.saveArena(a); } else msg.send(ctx.getSender(), "loot_tier_missing"); }));

        // items
        mgr.command(loot.literal("item").literal("add").argument(StringArgument.of("tier")).argument(IntegerArgument.of("weight"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); if(!(ctx.getSender() instanceof Player p)){ msg.send(ctx.getSender(), "players_only"); return;} var t=a.getLoot().tiers.get(ctx.get("tier")); if (t==null){msg.send(p, "loot_tier_missing");return;} ItemStack in=p.getInventory().getItemInMainHand(); if (in==null || in.getType()==Material.AIR){msg.send(p, "loot_item_hold");return;} t.items.add(new LootItem(in.getType(), ctx.get("weight"))); msg.send(p, "loot_item_added", java.util.Map.of("material", in.getType().name())); persistence.saveArena(a);}));
        mgr.command(loot.literal("item").literal("addid").argument(StringArgument.of("tier")).argument(StringArgument.of("material")).argument(IntegerArgument.of("weight"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var t=a.getLoot().tiers.get(ctx.get("tier")); if (t==null){msg.send(ctx.getSender(), "loot_tier_missing");return;} var m=Material.matchMaterial(ctx.get("material")); if (m==null){msg.send(ctx.getSender(), "loot_invalid_material");return;} t.items.add(new LootItem(m, ctx.get("weight"))); msg.send(ctx.getSender(), "loot_item_added", java.util.Map.of("material", m.name())); persistence.saveArena(a);}));
        mgr.command(loot.literal("item").literal("list").argument(StringArgument.of("tier")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); var t=a.getLoot().tiers.get(ctx.get("tier")); if (t==null){msg.send(ctx.getSender(), "loot_tier_missing");return;} for (int i=0;i<t.items.size();i++){ var it=t.items.get(i); msg.send(ctx.getSender(), "loot_tier_item_line", java.util.Map.of("index", String.valueOf(i), "material", it.material.name(), "weight", String.valueOf(it.weight))); }}));
        mgr.command(loot.literal("item").literal("setweight").argument(StringArgument.of("tier")).argument(IntegerArgument.of("index")).argument(IntegerArgument.of("weight"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var t=a.getLoot().tiers.get(ctx.get("tier")); int idx=ctx.get("index"); if (t==null){msg.send(ctx.getSender(), "loot_tier_missing");return;} if (idx<0 || idx>=t.items.size()){msg.send(ctx.getSender(), "invalid_index");return;} t.items.get(idx).weight=ctx.get("weight"); msg.send(ctx.getSender(), "loot_item_weight_set", java.util.Map.of("index", String.valueOf(idx), "weight", String.valueOf(t.items.get(idx).weight))); persistence.saveArena(a);}));
        mgr.command(loot.literal("item").literal("remove").argument(StringArgument.of("tier")).argument(IntegerArgument.of("index"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var t=a.getLoot().tiers.get(ctx.get("tier")); int idx=ctx.get("index"); if (t==null){msg.send(ctx.getSender(), "loot_tier_missing");return;} if (idx<0 || idx>=t.items.size()){msg.send(ctx.getSender(), "invalid_index");return;} t.items.remove(idx); msg.send(ctx.getSender(), "loot_item_removed", java.util.Map.of("index", String.valueOf(idx))); persistence.saveArena(a);}));
        mgr.command(loot.literal("item").literal("clear").argument(StringArgument.of("tier")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); var t=a.getLoot().tiers.get(ctx.get("tier")); if (t!=null) { t.items.clear(); msg.send(ctx.getSender(), "loot_item_cleared", java.util.Map.of("tier", t.name)); persistence.saveArena(a); } else msg.send(ctx.getSender(), "loot_tier_missing"); }));

        // loot scan around flow center
        mgr.command(loot.literal("scanworld").argument(IntegerArgument.optional("radius")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); int r=ctx.getOrDefault("radius", a.getFlow().getCenter()!=null?64:32); r=Math.max(8, Math.min(256, r)); var center=a.getFlow().getCenter(); if (center==null){ msg.send(ctx.getSender(), "flow_center_missing"); return; } int count=0; var w=center.getWorld(); for(int x=center.getBlockX()-r; x<=center.getBlockX()+r; x++){ for(int z=center.getBlockZ()-r; z<=center.getBlockZ()+r; z++){ for(int y=0; y<w.getMaxHeight(); y++){ var t=w.getBlockAt(x,y,z).getType(); if (t.name().endsWith("_CHEST")||t.name().endsWith("_BARREL")||t.name().contains("SHULKER_BOX")) count++; } } } msg.send(ctx.getSender(), "loot_scan_world", java.util.Map.of("count", String.valueOf(count), "radius", String.valueOf(r))); }));
        // loot scan and bind all to a profile within radius
        mgr.command(loot.literal("scanbind").argument(StringArgument.of("profile")).argument(IntegerArgument.optional("radius")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); String prof=ctx.get("profile"); if (!a.getLoot().profiles.containsKey(prof)){ msg.send(ctx.getSender(), "profile_not_found"); return; } int r=ctx.getOrDefault("radius", a.getFlow().getCenter()!=null?64:32); r=Math.max(8, Math.min(256, r)); var center=a.getFlow().getCenter(); if (center==null){ msg.send(ctx.getSender(), "flow_center_missing"); return; } int count=0; var w=center.getWorld(); for(int x=center.getBlockX()-r; x<=center.getBlockX()+r; x++){ for(int z=center.getBlockZ()-r; z<=center.getBlockZ()+r; z++){ for(int y=0; y<w.getMaxHeight(); y++){ var b=w.getBlockAt(x,y,z); var t=b.getType(); if (t.name().endsWith("_CHEST")||t.name().endsWith("_BARREL")||t.name().contains("SHULKER_BOX")) { a.getLoot().chestBindings.put(b.getLocation(), prof); count++; } } } } msg.send(ctx.getSender(), "loot_scan_bind", java.util.Map.of("count", String.valueOf(count), "profile", prof)); persistence.saveArena(a);}));

        // profiles
        mgr.command(loot.literal("profile").literal("list").handler(ctx -> {
            var a=resolveArena(ctx.get("arena"));
            if (a.getLoot().profiles.isEmpty()) { msg.send(ctx.getSender(), "loot_profile_empty"); return; }
            for (var p : a.getLoot().profiles.values()) msg.send(ctx.getSender(), "loot_profile_line", java.util.Map.of("profile", p.name, "tiers", String.valueOf(p.tiers.size())));
        }));
        mgr.command(loot.literal("profile").literal("add").argument(StringArgument.of("name")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); String n=ctx.get("name"); a.getLoot().profiles.put(n,new LootProfile(n)); msg.send(ctx.getSender(), "loot_profile_added", java.util.Map.of("profile", n)); persistence.saveArena(a);}));
        mgr.command(loot.literal("profile").literal("remove").argument(StringArgument.of("name")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); if (a.getLoot().profiles.remove(ctx.get("name"))!=null) { msg.send(ctx.getSender(), "loot_profile_removed"); persistence.saveArena(a);} else msg.send(ctx.getSender(), "profile_not_found"); }));
        mgr.command(loot.literal("profile").literal("rename").argument(StringArgument.of("old")).argument(StringArgument.of("new"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var p=a.getLoot().profiles.remove(ctx.get("old")); if (p==null){msg.send(ctx.getSender(), "profile_not_found");return;} p.name=ctx.get("new"); a.getLoot().profiles.put(p.name,p); msg.send(ctx.getSender(), "loot_profile_renamed", java.util.Map.of("profile", p.name)); persistence.saveArena(a);}));
        mgr.command(loot.literal("profile").literal("info").argument(StringArgument.of("name")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); var p=a.getLoot().profiles.get(ctx.get("name")); if (p==null){msg.send(ctx.getSender(), "profile_not_found");return;} for (var e: p.tiers.entrySet()) msg.send(ctx.getSender(), "loot_profile_entry", java.util.Map.of("tier", e.getKey(), "rolls", String.valueOf(e.getValue()))); }));
        mgr.command(loot.literal("profile").literal("tier").literal("add").argument(StringArgument.of("profile")).argument(StringArgument.of("tier")).argument(IntegerArgument.of("rolls"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var p=a.getLoot().profiles.get(ctx.get("profile")); if (p==null){msg.send(ctx.getSender(), "profile_not_found");return;} p.tiers.put(ctx.get("tier"), ctx.get("rolls")); msg.send(ctx.getSender(), "loot_profile_tier_added", java.util.Map.of("tier", ctx.get("tier"), "rolls", String.valueOf(ctx.get("rolls")))); persistence.saveArena(a);}));
        mgr.command(loot.literal("profile").literal("tier").literal("setrolls").argument(StringArgument.of("profile")).argument(StringArgument.of("tier")).argument(IntegerArgument.of("rolls"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var p=a.getLoot().profiles.get(ctx.get("profile")); if (p==null){msg.send(ctx.getSender(), "profile_not_found");return;} p.tiers.put(ctx.get("tier"), ctx.get("rolls")); msg.send(ctx.getSender(), "loot_profile_tier_updated", java.util.Map.of("tier", ctx.get("tier"), "rolls", String.valueOf(ctx.get("rolls")))); persistence.saveArena(a);}));
        mgr.command(loot.literal("profile").literal("tier").literal("remove").argument(StringArgument.of("profile")).argument(StringArgument.of("tier"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var p=a.getLoot().profiles.get(ctx.get("profile")); if (p!=null && p.tiers.remove(ctx.get("tier"))!=null) { msg.send(ctx.getSender(), "loot_profile_tier_removed", java.util.Map.of("tier", ctx.get("tier"))); persistence.saveArena(a);} else msg.send(ctx.getSender(), "profile_not_found");}));
        mgr.command(loot.literal("profile").literal("clear").argument(StringArgument.of("profile")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); var p=a.getLoot().profiles.get(ctx.get("profile")); if (p!=null) { p.tiers.clear(); msg.send(ctx.getSender(), "loot_profile_cleared", java.util.Map.of("profile", p.name)); persistence.saveArena(a); } else msg.send(ctx.getSender(), "profile_not_found"); }));

        // chest bindings
        mgr.command(loot.literal("chest").literal("bind").argument(StringArgument.of("profile")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); var p=asPlayer(ctx.getSender()); if (p==null) return; Block b=p.getTargetBlockExact(6); if (b==null || !(b.getState() instanceof Container)) { msg.send(p, "chest_look"); return; } String prof=ctx.get("profile"); if (!a.getLoot().profiles.containsKey(prof)) { msg.send(p, "profile_not_found"); return; } a.getLoot().chestBindings.put(b.getLocation(), prof); msg.send(p, "chest_bound"); persistence.saveArena(a);}));
        mgr.command(loot.literal("chest").literal("unbind").handler(ctx -> { var a=resolveArena(ctx.get("arena")); var p=asPlayer(ctx.getSender()); if (p==null) return; Block b=p.getTargetBlockExact(6); if (b==null) { msg.send(p, "chest_target_block"); return; } a.getLoot().chestBindings.remove(b.getLocation()); msg.send(p, "chest_unbound"); persistence.saveArena(a);}));
        mgr.command(loot.literal("chest").literal("info").handler(ctx -> { var a=resolveArena(ctx.get("arena")); var p=asPlayer(ctx.getSender()); if (p==null) return; Block b=p.getTargetBlockExact(6); if (b==null) { msg.send(p, "chest_target_block"); return; } String prof=a.getLoot().chestBindings.get(b.getLocation()); if (prof==null) msg.send(p, "chest_info_none"); else msg.send(p, "chest_info_profile", java.util.Map.of("profile", prof)); }));

        // refill / preview / validate
        mgr.command(loot.literal("refill").handler(ctx -> { var a=resolveArena(ctx.get("arena")); new LootService().refillAllThrottled(plugin, a, 10); msg.send(ctx.getSender(), "loot_refill_started"); }));
        // loot scan [radius]
        mgr.command(loot.literal("scan").argument(IntegerArgument.optional("radius"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); if(!(ctx.getSender() instanceof Player p)){ msg.send(ctx.getSender(), "players_only"); return;} int r=ctx.getOrDefault("radius", 16); r=Math.max(4, Math.min(64, r)); var w=p.getWorld(); int count=0; java.util.List<String> samples=new java.util.ArrayList<>(); for(int dx=-r;dx<=r;dx++){ for(int dz=-r;dz<=r;dz++){ for(int dy=-2;dy<=2;dy++){ int x=p.getLocation().getBlockX()+dx; int y=p.getLocation().getBlockY()+dy; int z=p.getLocation().getBlockZ()+dz; var type=w.getBlockAt(x,y,z).getType(); if (type.name().endsWith("_CHEST") || type.name().endsWith("_BARREL") || type.name().contains("SHULKER_BOX")) { count++; if (samples.size()<10) samples.add(x+","+y+","+z); } } } } msg.send(p, "loot_scan_player", java.util.Map.of("count", String.valueOf(count), "radius", String.valueOf(r))); if(!samples.isEmpty()) msg.send(p, "loot_scan_samples", java.util.Map.of("samples", String.join("; ", samples))); }));
        mgr.command(loot.literal("preview").argument(StringArgument.of("profile")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); if(!(ctx.getSender() instanceof Player p)){ msg.send(ctx.getSender(), "players_only"); return;} var items=new LootService().generateForProfile(a, ctx.get("profile")); String title = msg.legacy("loot_preview_title"); if (title == null || title.isBlank()) title = "Preview"; var inv=Bukkit.createInventory(null,27,title); new LootService().refillAll(a); // use inventory
            // Fill the preview inventory then open
            int i=0; for (ItemStack it: items) { if (i>=inv.getSize()) break; inv.setItem(i++, it); } p.openInventory(inv); }));
        mgr.command(loot.literal("validate").handler(ctx -> { var a=resolveArena(ctx.get("arena")); var issues=new java.util.ArrayList<String>(); if (a.getLoot().profiles.isEmpty()) issues.add("no profiles"); for (var p : a.getLoot().profiles.values()) { for (var tn : p.tiers.keySet()) if (!a.getLoot().tiers.containsKey(tn)) issues.add("profile "+p.name+" missing tier "+tn); } if (issues.isEmpty()) msg.send(ctx.getSender(), "loot_validate_ok"); else msg.send(ctx.getSender(), "loot_validate_issues", java.util.Map.of("issues", String.join(", ", issues))); }));

        // /hg top <wins|kills|deaths|elo> [limit]
        mgr.command(root.literal("top")
                .argument(StringArgument.<CommandSender>builder("stat").withSuggestionsProvider((c, s) -> List.of("wins","kills","deaths","elo")))
                .argument(IntegerArgument.optional("limit"))
                .handler(ctx -> {
                    String stat = ctx.get("stat");
                    Integer limit = ctx.getOrDefault("limit", 10);
                    var rows = stats.top(stat, limit);
                    msg.send(ctx.getSender(), "stats_top_header", java.util.Map.of("stat", stat, "limit", String.valueOf(limit)));
                    int i=1; for (String row : rows) sendLine(ctx.getSender(), "stats_top_entry", java.util.Map.of("index", String.valueOf(i++), "value", row));
                }));

        // /hg stats [player]
        mgr.command(root.literal("stats").handler(ctx -> {
            if (!(ctx.getSender() instanceof Player p)) { msg.send(ctx.getSender(), "players_only"); return; }
            sendStats(ctx.getSender(), p.getUniqueId());
        }));
        mgr.command(root.literal("stats").argument(StringArgument.of("player")).handler(ctx -> {
            String name = ctx.get("player"); var off = Bukkit.getOfflinePlayer(name); if (off==null || (off.getUniqueId()==null && !off.hasPlayedBefore())) { msg.send(ctx.getSender(), "not_found"); return; }
            sendStats(ctx.getSender(), off.getUniqueId());
        }));

        // Stats admin
        mgr.command(admin.literal("resetstats").argument(StringArgument.of("who")).handler(ctx -> {
            String who = ctx.get("who");
            if (who.equalsIgnoreCase("all")) { stats.resetAll(); msg.send(ctx.getSender(), "stats_reset_all"); return; }
            var off = Bukkit.getOfflinePlayer(who); if (off==null || off.getUniqueId()==null) { msg.send(ctx.getSender(), "not_found"); return; }
            stats.reset(off.getUniqueId()); msg.send(ctx.getSender(), "stats_reset_player", java.util.Map.of("player", who));
        }));
        mgr.command(admin.literal("statsset").argument(StringArgument.of("player")).argument(StringArgument.of("key")).argument(IntegerArgument.of("value"))
                .handler(ctx -> { String who=ctx.get("player"); String key=ctx.get("key"); int val=ctx.get("value"); var off=Bukkit.getOfflinePlayer(who); if (off==null || off.getUniqueId()==null) { msg.send(ctx.getSender(), "not_found"); return; } stats.set(off.getUniqueId(), key, val); msg.send(ctx.getSender(), "stats_set_value", java.util.Map.of("player", who, "key", key, "value", String.valueOf(val))); }));
        mgr.command(admin.literal("elo").argument(StringArgument.of("player")).argument(IntegerArgument.of("value"))
                .handler(ctx -> { String who=ctx.get("player"); int val=ctx.get("value"); var off=Bukkit.getOfflinePlayer(who); if (off==null || off.getUniqueId()==null) { msg.send(ctx.getSender(), "not_found"); return; } stats.set(off.getUniqueId(), "elo", val); msg.send(ctx.getSender(), "stats_set_elo", java.util.Map.of("player", who, "value", String.valueOf(val))); }));

        // Airdrop commands
        var ad = scoped.literal("airdrop");
        // tiers
        mgr.command(ad.literal("tier").literal("list").handler(ctx -> { var a=resolveArena(ctx.get("arena")); if (a.getAirdrop().tiers.isEmpty()) { msg.send(ctx.getSender(), "loot_tier_empty"); return; } for (var t : a.getAirdrop().tiers.values()) msg.send(ctx.getSender(), "loot_tier_line", java.util.Map.of("tier", t.name, "weight", String.valueOf(t.weight), "items", String.valueOf(t.items.size()))); }));
        mgr.command(ad.literal("tier").literal("add").argument(StringArgument.of("tier")).argument(IntegerArgument.optional("weight"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); String n=ctx.get("tier"); int w=ctx.getOrDefault("weight",1); a.getAirdrop().tiers.put(n,new LootTier(n,w)); msg.send(ctx.getSender(), "loot_tier_added", java.util.Map.of("tier", n, "weight", String.valueOf(w))); persistence.saveArena(a);}));
        mgr.command(ad.literal("tier").literal("remove").argument(StringArgument.of("tier")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); if (a.getAirdrop().tiers.remove(ctx.get("tier"))!=null) { msg.send(ctx.getSender(), "loot_tier_removed"); persistence.saveArena(a);} else msg.send(ctx.getSender(), "loot_tier_missing"); }));
        mgr.command(ad.literal("tier").literal("rename").argument(StringArgument.of("old")).argument(StringArgument.of("new"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var t=a.getAirdrop().tiers.remove(ctx.get("old")); if (t==null){msg.send(ctx.getSender(), "loot_tier_missing"); return;} t.name=ctx.get("new"); a.getAirdrop().tiers.put(t.name,t); msg.send(ctx.getSender(), "loot_tier_renamed", java.util.Map.of("tier", t.name)); persistence.saveArena(a);}));
        mgr.command(ad.literal("tier").literal("weight").argument(StringArgument.of("tier")).argument(IntegerArgument.of("weight"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var t=a.getAirdrop().tiers.get(ctx.get("tier")); if (t==null){msg.send(ctx.getSender(), "loot_tier_missing"); return;} t.weight=ctx.get("weight"); msg.send(ctx.getSender(), "loot_tier_weight_set", java.util.Map.of("tier", t.name, "weight", String.valueOf(t.weight))); persistence.saveArena(a);}));
        // items
        mgr.command(ad.literal("item").literal("add").argument(StringArgument.of("tier")).argument(IntegerArgument.of("weight"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); if(!(ctx.getSender() instanceof Player p)){ msg.send(ctx.getSender(), "players_only");return;} var t=a.getAirdrop().tiers.get(ctx.get("tier")); if (t==null){msg.send(p, "loot_tier_missing");return;} ItemStack in=p.getInventory().getItemInMainHand(); if (in==null || in.getType()==Material.AIR){msg.send(p, "loot_item_hold");return;} t.items.add(new LootItem(in.getType(), ctx.get("weight"))); msg.send(p, "loot_item_added", java.util.Map.of("material", in.getType().name())); persistence.saveArena(a);}));
        mgr.command(ad.literal("item").literal("addid").argument(StringArgument.of("tier")).argument(StringArgument.of("material")).argument(IntegerArgument.of("weight"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var t=a.getAirdrop().tiers.get(ctx.get("tier")); if (t==null){msg.send(ctx.getSender(), "loot_tier_missing");return;} var m=Material.matchMaterial(ctx.get("material")); if (m==null){msg.send(ctx.getSender(), "loot_invalid_material");return;} t.items.add(new LootItem(m, ctx.get("weight"))); msg.send(ctx.getSender(), "loot_item_added", java.util.Map.of("material", m.name())); persistence.saveArena(a);}));
        mgr.command(ad.literal("item").literal("list").argument(StringArgument.of("tier")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); var t=a.getAirdrop().tiers.get(ctx.get("tier")); if (t==null){msg.send(ctx.getSender(), "loot_tier_missing");return;} for (int i=0;i<t.items.size();i++){ var it=t.items.get(i); msg.send(ctx.getSender(), "loot_tier_item_line", java.util.Map.of("index", String.valueOf(i), "material", it.material.name(), "weight", String.valueOf(it.weight))); }}));
        mgr.command(ad.literal("item").literal("setweight").argument(StringArgument.of("tier")).argument(IntegerArgument.of("index")).argument(IntegerArgument.of("weight"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var t=a.getAirdrop().tiers.get(ctx.get("tier")); int idx=ctx.get("index"); if (t==null){msg.send(ctx.getSender(), "loot_tier_missing");return;} if (idx<0 || idx>=t.items.size()){msg.send(ctx.getSender(), "invalid_index");return;} t.items.get(idx).weight=ctx.get("weight"); msg.send(ctx.getSender(), "loot_item_weight_set", java.util.Map.of("index", String.valueOf(idx), "weight", String.valueOf(t.items.get(idx).weight))); persistence.saveArena(a);}));
        mgr.command(ad.literal("item").literal("remove").argument(StringArgument.of("tier")).argument(IntegerArgument.of("index"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var t=a.getAirdrop().tiers.get(ctx.get("tier")); int idx=ctx.get("index"); if (t==null){msg.send(ctx.getSender(), "loot_tier_missing");return;} if (idx<0 || idx>=t.items.size()){msg.send(ctx.getSender(), "invalid_index");return;} t.items.remove(idx); msg.send(ctx.getSender(), "loot_item_removed", java.util.Map.of("index", String.valueOf(idx))); persistence.saveArena(a);}));
        mgr.command(ad.literal("item").literal("clear").argument(StringArgument.of("tier")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); var t=a.getAirdrop().tiers.get(ctx.get("tier")); if (t!=null) { t.items.clear(); msg.send(ctx.getSender(), "loot_item_cleared", java.util.Map.of("tier", t.name)); persistence.saveArena(a); } else msg.send(ctx.getSender(), "loot_tier_missing"); }));
        // profiles
        mgr.command(ad.literal("profile").literal("list").handler(ctx -> { var a=resolveArena(ctx.get("arena")); for (var p : a.getAirdrop().profiles.values()) ctx.getSender().sendMessage(Component.text(p.name+" tiers="+p.tiers.size(), NamedTextColor.GRAY)); }));
        mgr.command(ad.literal("profile").literal("add").argument(StringArgument.of("name")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); String n=ctx.get("name"); a.getAirdrop().profiles.put(n,new LootProfile(n)); ctx.getSender().sendMessage(Component.text("Profile added.", NamedTextColor.GREEN)); persistence.saveArena(a);}));
        mgr.command(ad.literal("profile").literal("remove").argument(StringArgument.of("name")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); a.getAirdrop().profiles.remove(ctx.get("name")); ctx.getSender().sendMessage(Component.text("Profile removed.", NamedTextColor.YELLOW)); persistence.saveArena(a);}));
        mgr.command(ad.literal("profile").literal("rename").argument(StringArgument.of("old")).argument(StringArgument.of("new"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var p=a.getAirdrop().profiles.remove(ctx.get("old")); if (p==null){ctx.getSender().sendMessage(Component.text("Not found.", NamedTextColor.RED));return;} p.name=ctx.get("new"); a.getAirdrop().profiles.put(p.name,p); ctx.getSender().sendMessage(Component.text("Renamed.", NamedTextColor.YELLOW)); persistence.saveArena(a);}));
        mgr.command(ad.literal("profile").literal("info").argument(StringArgument.of("name")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); var p=a.getAirdrop().profiles.get(ctx.get("name")); if (p==null){ctx.getSender().sendMessage(Component.text("Not found.", NamedTextColor.RED));return;} for (var e: p.tiers.entrySet()) ctx.getSender().sendMessage(Component.text(e.getKey()+": rolls="+e.getValue(), NamedTextColor.YELLOW)); }));
        mgr.command(ad.literal("profile").literal("tier").literal("add").argument(StringArgument.of("profile")).argument(StringArgument.of("tier")).argument(IntegerArgument.of("rolls"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var p=a.getAirdrop().profiles.get(ctx.get("profile")); if (p==null){ctx.getSender().sendMessage(Component.text("Profile not found.", NamedTextColor.RED));return;} p.tiers.put(ctx.get("tier"), ctx.get("rolls")); ctx.getSender().sendMessage(Component.text("Tier added to profile.", NamedTextColor.GREEN)); persistence.saveArena(a);}));
        mgr.command(ad.literal("profile").literal("tier").literal("setrolls").argument(StringArgument.of("profile")).argument(StringArgument.of("tier")).argument(IntegerArgument.of("rolls"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var p=a.getAirdrop().profiles.get(ctx.get("profile")); if (p==null){ctx.getSender().sendMessage(Component.text("Profile not found.", NamedTextColor.RED));return;} p.tiers.put(ctx.get("tier"), ctx.get("rolls")); ctx.getSender().sendMessage(Component.text("Rolls updated.", NamedTextColor.GREEN)); persistence.saveArena(a);}));
        mgr.command(ad.literal("profile").literal("tier").literal("remove").argument(StringArgument.of("profile")).argument(StringArgument.of("tier"))
                .handler(ctx -> { var a=resolveArena(ctx.get("arena")); var p=a.getAirdrop().profiles.get(ctx.get("profile")); if (p!=null) p.tiers.remove(ctx.get("tier")); ctx.getSender().sendMessage(Component.text("Removed.", NamedTextColor.YELLOW)); persistence.saveArena(a);}));
        mgr.command(ad.literal("profile").literal("clear").argument(StringArgument.of("profile")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); var p=a.getAirdrop().profiles.get(ctx.get("profile")); if (p!=null) p.tiers.clear(); ctx.getSender().sendMessage(Component.text("Cleared.", NamedTextColor.YELLOW)); persistence.saveArena(a);}));
        // locations
        mgr.command(ad.literal("loc").literal("add").argument(StringArgument.of("profile")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); var p=asPlayer(ctx.getSender()); if(p==null)return; String prof=ctx.get("profile"); if(!a.getAirdrop().profiles.containsKey(prof)){msg.send(p, "profile_not_found");return;} var al=new Arena.AirdropLocation(); al.loc=p.getLocation(); al.profile=prof; a.getAirdrop().locations.add(al); msg.send(p, "airdrop_loc_added"); persistence.saveArena(a);}));
        mgr.command(ad.literal("loc").literal("remove").argument(IntegerArgument.of("index")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); int idx=ctx.get("index"); if (idx<1||idx>a.getAirdrop().locations.size()){msg.send(ctx.getSender(), "invalid_index");return;} a.getAirdrop().locations.remove(idx-1); msg.send(ctx.getSender(), "airdrop_loc_removed"); persistence.saveArena(a);}));
        mgr.command(ad.literal("loc").literal("list").handler(ctx -> { var a=resolveArena(ctx.get("arena")); if (a.getAirdrop().locations.isEmpty()) { msg.send(ctx.getSender(), "airdrop_loc_empty"); return; } int i=1; for (var l : a.getAirdrop().locations) { var L=l.loc; sendLine(ctx.getSender(), "airdrop_loc_line", java.util.Map.of("index", String.valueOf(i++), "world", L.getWorld().getName(), "x", String.valueOf(L.getBlockX()), "y", String.valueOf(L.getBlockY()), "z", String.valueOf(L.getBlockZ()), "profile", l.profile)); }}));
        // spawn actions
        mgr.command(ad.literal("spawn").argument(IntegerArgument.of("index")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); int idx=ctx.get("index"); if (idx<1||idx>a.getAirdrop().locations.size()){msg.send(ctx.getSender(), "invalid_index");return;} var loc=a.getAirdrop().locations.get(idx-1);
            var world = a.world().orElse(null); if(world==null){msg.send(ctx.getSender(), "world_not_set"); return;} var L=loc.loc; int y=world.getHighestBlockYAt(L); var block=world.getBlockAt(L.getBlockX(), y, L.getBlockZ()); block.setType(Material.CHEST,false); if(block.getState() instanceof Container c){ c.getInventory().clear(); for (ItemStack it : genAirdrop(a, loc.profile)) { c.getInventory().addItem(it); } } msg.send(ctx.getSender(), "airdrop_spawned"); }));
        mgr.command(ad.literal("spawnhere").argument(StringArgument.of("profile")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); var p=asPlayer(ctx.getSender()); if(p==null)return; var world=a.world().orElse(null); if(world==null){msg.send(p, "world_not_set"); return;} String prof=ctx.get("profile"); if(!a.getAirdrop().profiles.containsKey(prof)){msg.send(p, "profile_not_found"); return;} var L=p.getLocation(); int y=world.getHighestBlockYAt(L); var block=world.getBlockAt(L.getBlockX(), y, L.getBlockZ()); block.setType(Material.CHEST,false); if(block.getState() instanceof Container c){ c.getInventory().clear(); for (ItemStack it : genAirdrop(a, prof)) { c.getInventory().addItem(it); } } msg.send(p, "airdrop_spawned"); }));
        // settings
        mgr.command(ad.literal("enable").handler(ctx -> { var a=resolveArena(ctx.get("arena")); a.getAirdrop().enabled=true; msg.send(ctx.getSender(), "airdrop_enabled"); persistence.saveArena(a);}));
        mgr.command(ad.literal("disable").handler(ctx -> { var a=resolveArena(ctx.get("arena")); a.getAirdrop().enabled=false; msg.send(ctx.getSender(), "airdrop_disabled"); persistence.saveArena(a);}));
        mgr.command(ad.literal("interval").argument(IntegerArgument.<CommandSender>builder("seconds").withMin(10)).handler(ctx -> { var a=resolveArena(ctx.get("arena")); a.getAirdrop().intervalSeconds=ctx.get("seconds"); msg.send(ctx.getSender(), "airdrop_interval_set", java.util.Map.of("seconds", String.valueOf(ctx.get("seconds")))); persistence.saveArena(a);}));
        mgr.command(ad.literal("setheight").argument(IntegerArgument.of("y")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); a.getAirdrop().dropHeight=ctx.get("y"); msg.send(ctx.getSender(), "airdrop_height_set", java.util.Map.of("y", String.valueOf(ctx.get("y")))); persistence.saveArena(a);}));
        mgr.command(ad.literal("speed").argument(IntegerArgument.of("value")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); a.getAirdrop().speed=ctx.get("value"); msg.send(ctx.getSender(), "airdrop_speed_set", java.util.Map.of("value", String.valueOf(ctx.get("value")))); persistence.saveArena(a);}));
        mgr.command(ad.literal("hologram").argument(StringArgument.of("onoff")).handler(ctx -> { var a=resolveArena(ctx.get("arena")); boolean on = isOn(ctx.get("onoff")); a.getAirdrop().hologram = on; msg.send(ctx.getSender(), "airdrop_hologram_state", java.util.Map.of("state", on?"enabled":"disabled")); persistence.saveArena(a);}));
        // validate
        mgr.command(ad.literal("validate").handler(ctx -> { var a=resolveArena(ctx.get("arena")); var issues=new java.util.ArrayList<String>(); if (a.getAirdrop().profiles.isEmpty()) issues.add("no profiles"); for (var p : a.getAirdrop().profiles.values()) { for (var tn : p.tiers.keySet()) if (!a.getAirdrop().tiers.containsKey(tn)) issues.add("profile "+p.name+" missing tier "+tn); } if (a.getAirdrop().locations.isEmpty()) issues.add("no locations"); if (issues.isEmpty()) msg.send(ctx.getSender(), "airdrop_validate_ok"); else msg.send(ctx.getSender(), "airdrop_validate_issues", java.util.Map.of("issues", String.join(", ", issues))); }));

        // Teams commands
        if (teams != null) {
            var team = root.literal("team");
            mgr.command(team.literal("create").argument(StringArgument.of("name")).handler(ctx -> {
                if (!requirePermission(ctx.getSender(), "hg.team")) return;
                var p = asPlayer(ctx.getSender()); if (p == null) return;
                if (!teamsAllowedHere(p)) return;
                try {
                    String name = ctx.get("name");
                    teams.createTeam(p.getUniqueId(), name);
                    msg.send(p, "team_created", java.util.Map.of("name", name));
                } catch (Exception ex) { handleTeamException(ctx.getSender(), ex); }
            }));
            mgr.command(team.literal("disband").handler(ctx -> {
                if (!requirePermission(ctx.getSender(), "hg.team.manage")) return;
                var p = asPlayer(ctx.getSender()); if (p==null) return;
                try { teams.disband(p.getUniqueId()); msg.send(p, "team_disbanded"); } catch (Exception ex) { handleTeamException(ctx.getSender(), ex); }
            }));
            mgr.command(team.literal("leave").handler(ctx -> {
                if (!requirePermission(ctx.getSender(), "hg.team")) return;
                var p = asPlayer(ctx.getSender()); if (p==null) return;
                try { teams.leave(p.getUniqueId()); msg.send(p, "team_left"); } catch (Exception ex) { handleTeamException(ctx.getSender(), ex); }
            }));
            mgr.command(team.literal("invite").argument(StringArgument.of("player")).handler(ctx -> {
                if (!requirePermission(ctx.getSender(), "hg.team.manage")) return;
                var p = asPlayer(ctx.getSender()); if (p==null) return; var target = Bukkit.getPlayerExact(ctx.get("player"));
                if (target==null) { msg.send(p, "team_error_target_missing", java.util.Map.of("player", ctx.get("player"))); return; }
                if (!teamsAllowedHere(p)) return;
                try {
                    teams.invite(p.getUniqueId(), target.getUniqueId());
                    msg.send(p, "team_invited", java.util.Map.of("player", target.getName()));
                    var teamName = teams.ofPlayer(p.getUniqueId()).map(t -> t.name).orElse("?");
                    msg.send(target, "team_invite_received", java.util.Map.of("leader", p.getName(), "team", teamName));
                } catch (Exception ex) { handleTeamException(ctx.getSender(), ex); }
            }));
            mgr.command(team.literal("join").argument(StringArgument.of("player")).handler(ctx -> {
                if (!requirePermission(ctx.getSender(), "hg.team")) return;
                var p = asPlayer(ctx.getSender()); if (p==null) return; var inviter = Bukkit.getPlayerExact(ctx.get("player"));
                if (inviter==null) { msg.send(p, "team_error_target_missing", java.util.Map.of("player", ctx.get("player"))); return; }
                if (!teamsAllowedHere(p)) return;
                try {
                    teams.join(p.getUniqueId(), inviter.getUniqueId());
                    String teamName = teams.ofPlayer(p.getUniqueId()).map(t -> t.name).orElse("?");
                    msg.send(p, "team_joined", java.util.Map.of("team", teamName));
                } catch (Exception ex) { handleTeamException(ctx.getSender(), ex); }
            }));
            mgr.command(team.literal("kick").argument(StringArgument.of("player")).handler(ctx -> {
                if (!requirePermission(ctx.getSender(), "hg.team.manage")) return;
                var p = asPlayer(ctx.getSender()); if (p==null) return; var target = Bukkit.getOfflinePlayer((String)ctx.get("player"));
                try {
                    teams.kick(p.getUniqueId(), target.getUniqueId());
                    String targetName = target.getName() != null ? target.getName() : ctx.get("player");
                    msg.send(p, "team_kicked", java.util.Map.of("player", targetName));
                } catch (Exception ex) { handleTeamException(ctx.getSender(), ex); }
            }));
            mgr.command(team.literal("friendlyfire").argument(StringArgument.of("onoff")).handler(ctx -> {
                if (!requirePermission(ctx.getSender(), "hg.team.manage")) return;
                var p = asPlayer(ctx.getSender()); if (p==null) return; boolean on = isOn(ctx.get("onoff"));
                try { teams.setFriendlyFire(p.getUniqueId(), on); msg.send(p, on?"team_friendlyfire_on":"team_friendlyfire_off"); } catch (Exception ex) { handleTeamException(ctx.getSender(), ex); }
            }));
        }
    }

    private Arena requireArena(String name) {
        return registry.get(name).orElse(null);
    }

    private Arena resolveArena(String name) {
        return registry.get(name).orElse(null);
    }

    private Arena requireArena(cloud.commandframework.context.CommandContext<CommandSender> ctx) {
        if (ctx.contains("arena")) {
            return resolveArena(ctx.get("arena"));
        }
        return requireSelection(ctx.getSender());
    }

    private Arena requireSelection(CommandSender sender) {
        var selected = getSelectedArena(sender);
        if (selected == null) {
            msg.send(sender, "arena_select_required");
        }
        return selected;
    }

    private void setSelectedArena(CommandSender sender, Arena arena) {
        selectedArena.put(selectionKey(sender), arena.getName());
    }

    private Arena getSelectedArena(CommandSender sender) {
        var key = selectionKey(sender);
        String name = selectedArena.get(key);
        if (name == null) return null;
        var arena = requireArena(name);
        if (arena == null) {
            selectedArena.remove(key);
        }
        return arena;
    }

    private String selectionKey(CommandSender sender) {
        if (sender instanceof Player player) {
            return player.getUniqueId().toString();
        }
        return "console:" + sender.getName();
    }

    private static class PendingArenaAction {
        final Consumer<CommandSender> action;
        final long expiresAt;
        final String description;
        PendingArenaAction(Consumer<CommandSender> action, long expiresAt, String description) {
            this.action = action;
            this.expiresAt = expiresAt;
            this.description = description;
        }
        boolean expired() { return System.currentTimeMillis() > expiresAt; }
    }

    private String queueArenaAction(String description, Consumer<CommandSender> action) {
        String token;
        do {
            token = Integer.toHexString(ThreadLocalRandom.current().nextInt(0x1000000));
        } while (pendingArenaActions.containsKey(token));
        pendingArenaActions.put(token, new PendingArenaAction(action, System.currentTimeMillis() + 60000L, description));
        return token;
    }

    private void handleArenaDelete(CommandContext<CommandSender> ctx) {
        String name = ctx.get("name");
        var arena = resolveArena(name);
        if (arena == null) { msg.send(ctx.getSender(), "arena_not_found"); return; }
        String token = queueArenaAction("delete arena " + name, sender -> {
            var target = resolveArena(name);
            if (target == null) { msg.send(sender, "arena_not_found"); return; }
            matchService.stop(target);
            registry.remove(name);
            persistence.deleteArenaFile(name);
            clearSelection(name);
            msg.send(sender, "arena_deleted", java.util.Map.of("name", name));
        });
        msg.send(ctx.getSender(), "arena_confirm_prompt", java.util.Map.of("token", token, "action", "delete " + name));
    }

    private void handleArenaRename(CommandContext<CommandSender> ctx) {
        String from = ctx.get("from");
        String to = ctx.get("to");
        var source = resolveArena(from);
        if (source == null) { msg.send(ctx.getSender(), "arena_not_found"); return; }
        if (resolveArena(to) != null) { msg.send(ctx.getSender(), "arena_exists", java.util.Map.of("name", to)); return; }
        String token = queueArenaAction("rename arena " + from + " to " + to, sender -> {
            var current = resolveArena(from);
            if (current == null) { msg.send(sender, "arena_not_found"); return; }
            matchService.stop(current);
            var snapshot = persistence.serializeArena(current);
            registry.remove(from);
            persistence.deleteArenaFile(from);
            Arena target = registry.ensure(to);
            persistence.loadInto(target, snapshot);
            persistence.saveArena(target);
            renameSelection(from, to);
            msg.send(sender, "arena_renamed", java.util.Map.of("name", to));
            showArenaSummary(sender, target);
        });
        msg.send(ctx.getSender(), "arena_confirm_prompt", java.util.Map.of("token", token, "action", "rename " + from + " to " + to));
    }

    private void handleArenaClone(CommandContext<CommandSender> ctx) {
        String sourceName = ctx.get("source");
        String targetName = ctx.get("target");
        var source = resolveArena(sourceName);
        if (source == null) { msg.send(ctx.getSender(), "arena_not_found"); return; }
        if (resolveArena(targetName) != null) { msg.send(ctx.getSender(), "arena_exists", java.util.Map.of("name", targetName)); return; }
        String token = queueArenaAction("clone arena " + sourceName + " to " + targetName, sender -> {
            var current = resolveArena(sourceName);
            if (current == null) { msg.send(sender, "arena_not_found"); return; }
            var snapshot = persistence.serializeArena(current);
            Arena target = registry.ensure(targetName);
            persistence.loadInto(target, snapshot);
            persistence.saveArena(target);
            msg.send(sender, "arena_cloned", java.util.Map.of("name", targetName));
            showArenaSummary(sender, target);
        });
        msg.send(ctx.getSender(), "arena_confirm_prompt", java.util.Map.of("token", token, "action", "clone " + sourceName + " to " + targetName));
    }

    private void handleArenaConfirm(CommandContext<CommandSender> ctx) {
        String token = ctx.get("token");
        PendingArenaAction pending = pendingArenaActions.remove(token);
        if (pending == null || pending.expired()) {
            msg.send(ctx.getSender(), "arena_confirm_unknown");
            return;
        }
        pending.action.accept(ctx.getSender());
        msg.send(ctx.getSender(), "arena_confirm_done", java.util.Map.of("action", pending.description));
    }

    private void clearSelection(String name) {
        selectedArena.entrySet().removeIf(e -> e.getValue().equalsIgnoreCase(name));
    }

    private void renameSelection(String oldName, String newName) {
        selectedArena.replaceAll((key, value) -> value.equalsIgnoreCase(oldName) ? newName : value);
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(Component.text("/hg list, /hg status <arena>, /hg join <arena>, /hg leave", NamedTextColor.YELLOW));
        if (sender.hasPermission("hg.admin")) sender.sendMessage(Component.text("Admin: /hg start|stop|restart <arena>, /hg <arena> setworld|setlobby|setend|setspectator, spawn, flow, lobby minplayers|countdown, grace", NamedTextColor.GRAY));
    }

    private void sendTeamHelp(CommandSender sender) {
        msg.send(sender, "help_team_header");
        msg.send(sender, "help_team_create");
        msg.send(sender, "help_team_invite");
        msg.send(sender, "help_team_join");
        msg.send(sender, "help_team_leave");
        msg.send(sender, "help_team_disband");
        msg.send(sender, "help_team_kick");
        msg.send(sender, "help_team_friendlyfire");
        msg.send(sender, "help_team_perms_header");
        msg.send(sender, "help_team_perm_player");
        msg.send(sender, "help_team_perm_manage");
    }

    private List<String> arenaNames() {
        return registry.all().stream().map(Arena::getName).sorted(String::compareToIgnoreCase).toList();
    }

    private void showStatus(CommandSender sender, Arena a) {
        sender.sendMessage(Component.text(a.getName(), NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("World: "+(a.getWorldName()==null?"(unset)":a.getWorldName()), NamedTextColor.GRAY));
        sender.sendMessage(Component.text("Enabled: "+a.isEnabled()+"  Locked: "+a.isLocked()+"  Queue: "+(!a.isLocked()?"Open":"Closed"), NamedTextColor.GRAY));
        sender.sendMessage(Component.text("Autostart: "+a.isAutostart()+"  HUD[S/A/B]: "+a.isHudScoreboard()+"/"+a.isHudActionbar()+"/"+a.isHudBossbar(), NamedTextColor.GRAY));
        sender.sendMessage(Component.text("Players: "+a.getPlayers().size()+"  Spectators: "+a.getSpectators().size(), NamedTextColor.GRAY));
        sender.sendMessage(Component.text("Spawns: "+a.getSpawns().size(), NamedTextColor.GRAY));
    }

    private void showArenaSummary(CommandSender sender, Arena a) {
        boolean selected = isSelected(sender, a);
        String world = a.getWorldName() == null ? "(unset)" : a.getWorldName();
        String status = (a.isEnabled() ? "enabled" : "disabled") + (a.isLocked() ? ", locked" : "");
        Component line = Component.text((selected ? "* " : "  ") + a.getName() + " [" + status + "] " + world, NamedTextColor.YELLOW)
                .append(Component.text(" players=" + a.getPlayers().size(), NamedTextColor.GRAY));
        sender.sendMessage(line);
    }

    private boolean isSelected(CommandSender sender, Arena arena) {
        var selected = getSelectedArena(sender);
        return selected != null && selected.getName().equalsIgnoreCase(arena.getName());
    }

    private void sendLine(CommandSender sender, String key) {
        sender.sendMessage(msg.mini(key));
    }

    private void sendLine(CommandSender sender, String key, java.util.Map<String, String> placeholders) {
        sender.sendMessage(msg.mini(key, placeholders));
    }

    private void teleportTo(cloud.commandframework.context.CommandContext<CommandSender> ctx, String where) {
        if (!(ctx.getSender() instanceof Player p)) { msg.send(ctx.getSender(), "players_only"); return; }
        var a = resolveArena(ctx.get("arena"));
        switch (where.toLowerCase(Locale.ROOT)) {
            case "map" -> {
                var w = a.world().orElse(null); if (w==null) { msg.send(p, "world_not_set"); return; }
                p.teleport(w.getSpawnLocation()); msg.send(p, "teleport_map");
            }
            case "lobby" -> { var l=a.getLobby(); if (l==null) msg.send(p, "lobby_not_set"); else { p.teleport(l); msg.send(p, "teleport_success"); } }
            case "end" -> { var l=a.getEnd(); if (l==null) msg.send(p, "end_not_set"); else { p.teleport(l); msg.send(p, "teleport_success"); } }
        }
    }

    private void setLoc(CommandContext<CommandSender> ctx, String which) {
        if (!(ctx.getSender() instanceof Player p)) { msg.send(ctx.getSender(), "players_only"); return; }
        var a = requireArena(ctx);
        if (a == null) return;
        switch (which) {
            case "lobby" -> a.setLobby(p.getLocation());
            case "end" -> a.setEnd(p.getLocation());
            case "spectator" -> a.setSpectatorSpawn(p.getLocation());
        }
        msg.send(ctx.getSender(), "location_set", java.util.Map.of("which", which));
        persistence.saveArena(a);
    }

    private Player asPlayer(CommandSender sender) {
        if (sender instanceof Player p) return p;
        msg.send(sender, "players_only");
        return null;
    }

    private boolean requirePermission(CommandSender sender, String permission) {
        if (sender.hasPermission(permission)) return true;
        msg.send(sender, "no_permission", java.util.Map.of("perm", permission));
        return false;
    }

    private static boolean isSign(org.bukkit.Material m) {
        String n = m.name();
        return n.endsWith("_SIGN") || n.endsWith("_WALL_SIGN");
    }

    private boolean isOn(String onoff) {
        return onoff.equalsIgnoreCase("on") || onoff.equalsIgnoreCase("true") || onoff.equalsIgnoreCase("enable") || onoff.equalsIgnoreCase("enabled");
    }

    private String flag(boolean value) { return value ? "ON" : "OFF"; }

    private void sendConfigRule(CommandSender sender, String key, boolean value) {
        String normalized = key.replace('-', '_');
        msg.send(sender, "config_rule_"+normalized, java.util.Map.of("value", flag(value)));
    }

    private void handleTeamException(CommandSender sender, Exception ex) {
        if (ex instanceof dev.patric.battleroyale.core.TeamService.TeamException tex) {
            msg.send(sender, tex.key(), tex.placeholders());
            return;
        }
        if (ex instanceof IllegalStateException ise) {
            msg.send(sender, "team_error_general", java.util.Map.of("reason", ise.getMessage()==null?"error":ise.getMessage()));
            return;
        }
        msg.send(sender, "team_error_general", java.util.Map.of("reason", "error"));
    }

    private java.util.List<ItemStack> genAirdrop(Arena a, String profile) {
        var p = a.getAirdrop().profiles.get(profile); if (p==null) return java.util.List.of();
        java.util.Random rnd = new java.util.Random();
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        for (var e : p.tiers.entrySet()) {
            var t = a.getAirdrop().tiers.get(e.getKey()); if (t==null) continue;
            int rolls = e.getValue();
            for (int i=0;i<rolls;i++) {
                var li = t.roll(rnd); if (li!=null) out.add(new ItemStack(li.material, 1));
            }
        }
        return out;
    }

    private void sendStats(CommandSender sender, java.util.UUID id) {
        var r = stats.get(id);
        String name = (org.bukkit.Bukkit.getOfflinePlayer(id).getName()!=null?org.bukkit.Bukkit.getOfflinePlayer(id).getName():id.toString().substring(0,8));
        msg.send(sender, "stats_header", java.util.Map.of("player", name));
        msg.send(sender, "stats_line", java.util.Map.of(
                "wins", String.valueOf(r.wins),
                "kills", String.valueOf(r.kills),
                "deaths", String.valueOf(r.deaths),
                "elo", String.valueOf(r.elo)
        ));
        msg.send(sender, "stats_playtime", java.util.Map.of("seconds", String.valueOf(r.playtimeSeconds)));
    }

    private double numberDouble(Object value) {
        if (value instanceof Number n) return n.doubleValue();
        return Double.parseDouble(String.valueOf(value));
    }

    private int numberInt(Object value) {
        if (value instanceof Number n) return n.intValue();
        return Integer.parseInt(String.valueOf(value));
    }

    private boolean teamsAllowedHere(Player p) {
        if (teams == null) return true;
        for (Arena a : registry.all()) {
            if (a.getPlayers().contains(p.getUniqueId()) || a.getSpectators().contains(p.getUniqueId())) {
                if (!a.isTeamsAllowed()) {
                    msg.send(p, "arena_teams_disabled");
                    return false;
                }
            }
        }
        return true;
    }

    private void registerBlockListCommands(PaperCommandManager<CommandSender> mgr, Command.Builder<CommandSender> base, boolean whitelist) {
        mgr.command(base.literal("add").argument(StringArgument.of("material")).handler(ctx -> {
            var a = resolveArena(ctx.get("arena")); if (a==null) return;
            var mat = resolveMaterial(ctx.get("material"));
            if (mat == null) { msg.send(ctx.getSender(), "config_block_invalid"); return; }
            var target = whitelist ? a.getBlockBreakWhitelist() : a.getBlockBreakBlacklist();
            target.add(mat);
            msg.send(ctx.getSender(), whitelist ? "config_block_allow" : "config_blockblacklist_add", java.util.Map.of("material", mat.name()));
            persistence.saveArena(a);
        }));
        mgr.command(base.literal("remove").argument(StringArgument.of("material")).handler(ctx -> {
            var a = resolveArena(ctx.get("arena")); if (a==null) return;
            var mat = resolveMaterial(ctx.get("material"));
            if (mat == null) { msg.send(ctx.getSender(), "config_block_invalid"); return; }
            var target = whitelist ? a.getBlockBreakWhitelist() : a.getBlockBreakBlacklist();
            target.remove(mat);
            msg.send(ctx.getSender(), whitelist ? "config_block_remove" : "config_blockblacklist_remove", java.util.Map.of("material", mat.name()));
            persistence.saveArena(a);
        }));
        mgr.command(base.literal("clear").handler(ctx -> {
            var a = resolveArena(ctx.get("arena")); if (a==null) return;
            if (whitelist) a.getBlockBreakWhitelist().clear(); else a.getBlockBreakBlacklist().clear();
            msg.send(ctx.getSender(), whitelist ? "config_block_cleared" : "config_blockblacklist_cleared");
            persistence.saveArena(a);
        }));
        mgr.command(base.literal("list").handler(ctx -> {
            var a = resolveArena(ctx.get("arena")); if (a==null) return;
            var target = whitelist ? a.getBlockBreakWhitelist() : a.getBlockBreakBlacklist();
            if (target.isEmpty()) {
                msg.send(ctx.getSender(), whitelist ? "config_block_list_empty" : "config_blockblacklist_list_empty");
                return;
            }
            String list = target.stream().map(Enum::name).sorted().reduce((l,r)->l+", "+r).orElse("-");
            msg.send(ctx.getSender(), whitelist ? "config_block_list" : "config_blockblacklist_list", java.util.Map.of("list", list));
        }));
    }

    private Material resolveMaterial(String name) {
        if (name == null) return null;
        Material mat = Material.matchMaterial(name);
        if (mat == null) mat = Material.matchMaterial(name.toUpperCase(Locale.ROOT));
        return mat;
    }
}
