package dev.patric.battleroyale;

import dev.patric.battleroyale.core.ArenaRegistry;
import dev.patric.battleroyale.core.MatchService;
import dev.patric.battleroyale.core.ScoreboardService;
import dev.patric.battleroyale.core.Database;
import dev.patric.battleroyale.core.StatsService;
import dev.patric.battleroyale.core.loot.LootService;
import dev.patric.battleroyale.core.TeamService;
import dev.patric.battleroyale.listeners.ProtectionListener;
import dev.patric.battleroyale.listeners.CombatListener;
import dev.patric.battleroyale.listeners.SignListener;
import dev.patric.battleroyale.listeners.SpectatorProtectionListener;
import dev.patric.battleroyale.listeners.PlayerQuitListener;
import dev.patric.battleroyale.persistence.PersistenceService;
import dev.patric.battleroyale.commands.cloud.CommandRegistrar;
import dev.patric.battleroyale.config.ConfigService;
import dev.patric.battleroyale.i18n.MessageService;
import dev.patric.battleroyale.persistence.BackupService;
import dev.patric.battleroyale.util.Scheduler;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.Plugin;

public class BattleRoyalePlugin extends JavaPlugin {
    private ArenaRegistry arenaRegistry;
    private MatchService matchService;
    private ScoreboardService scoreboardService;
    private Database database;
    private PersistenceService persistence;
    private StatsService statsService;
    private LootService lootService;
    private TeamService teamService;
    private ConfigService configService;
    private MessageService messageService;
    private BackupService backupService;
    private int autosaveTaskId = -1;
    private Scheduler scheduler;

    @Override
    public void onEnable() {
        this.arenaRegistry = new ArenaRegistry(this);
        this.scoreboardService = new ScoreboardService();
        this.database = new Database(getDataFolder());
        this.database.init();
        this.statsService = new StatsService(database);
        this.matchService = new MatchService(this, arenaRegistry, scoreboardService, statsService);
        this.lootService = new LootService();
        this.teamService = new TeamService();
        this.persistence = new PersistenceService(getDataFolder());
        this.persistence.loadAll(arenaRegistry);
        this.persistence.loadTeams(teamService);
        this.configService = new ConfigService(this);
        this.messageService = new MessageService(this);
        this.backupService = new BackupService(getDataFolder());
        this.scheduler = new Scheduler(this);
        this.scoreboardService.setMessages(messageService);
        dev.patric.battleroyale.ui.HotbarGui.init(this);

        if (configService.isAutosaveEnabled()) {
            long period = configService.getAutosaveMinutes() * 60L * 20L;
            Runnable task = () -> {
                try {
                    // Take snapshot on main thread
                    java.util.concurrent.Future<java.util.Map<String, org.bukkit.configuration.file.YamlConfiguration>> fut = getServer().getScheduler().callSyncMethod(this, () -> persistence.snapshotAll(arenaRegistry));
                    var snaps = fut.get();
                    // Write snapshots asynchronously (we are already async)
                    persistence.writeAllSnapshots(snaps);
                    if (configService.isBackupsEnabled()) {
                        try { backupService.backupArenas(configService.getBackupRetention()); } catch (Exception ignored) {}
                    }
                } catch (Exception ignored) {}
            };
            if (scheduler.hasGlobalScheduler()) scheduler.runGlobalTimer(task, period, period);
            else this.autosaveTaskId = scheduler.runTimerAsync(task, period, period);
        }

        // Wire services
        this.matchService.setTeams(teamService);
        this.scoreboardService.setTeams(teamService);

        // Commands
        // Register Cloud commands for Brigadier completions
        new CommandRegistrar(this, arenaRegistry, matchService, persistence, statsService, messageService, scoreboardService)
                .withTeams(teamService)
                .register();

        // PlaceholderAPI (soft) registration
        Plugin papi = getServer().getPluginManager().getPlugin("PlaceholderAPI");
        if (papi != null) {
            try {
                new dev.patric.battleroyale.integrations.papi.BRPlaceholderExpansion(this, arenaRegistry, matchService, statsService).register();
                getLogger().info("Registered PlaceholderAPI expansion: %br_*");
            } catch (Throwable t) {
                getLogger().warning("Failed to register PlaceholderAPI expansion: " + t.getMessage());
            }
        }

        // Listeners
        getServer().getPluginManager().registerEvents(new ProtectionListener(arenaRegistry), this);
        getServer().getPluginManager().registerEvents(new CombatListener(arenaRegistry, matchService, this, statsService, teamService, messageService), this);
        getServer().getPluginManager().registerEvents(new SignListener(arenaRegistry, matchService), this);
        getServer().getPluginManager().registerEvents(new SpectatorProtectionListener(arenaRegistry), this);
        getServer().getPluginManager().registerEvents(new PlayerQuitListener(arenaRegistry, matchService), this);
        getServer().getPluginManager().registerEvents(new dev.patric.battleroyale.listeners.GameplayToggleListener(arenaRegistry), this);
        getServer().getPluginManager().registerEvents(new dev.patric.battleroyale.listeners.HotbarGuiListener(arenaRegistry, matchService, scoreboardService, messageService), this);

        getLogger().info("BattleRoyale enabled.");
    }

    @Override
    public void onDisable() {
        // Save arena data
        try { this.persistence.saveAll(arenaRegistry); } catch (Exception ignored) {}
        try { this.persistence.saveTeams(teamService); } catch (Exception ignored) {}
        if (autosaveTaskId != -1) getServer().getScheduler().cancelTask(autosaveTaskId);
        getLogger().info("BattleRoyale disabled.");
    }

    // Getters for services (used by listeners/commands)
    public ArenaRegistry getArenaRegistry() { return arenaRegistry; }
    public MatchService getMatchService() { return matchService; }
    public ScoreboardService getScoreboardService() { return scoreboardService; }
    public PersistenceService getPersistence() { return persistence; }
    public StatsService getStatsService() { return statsService; }
    public TeamService getTeamService() { return teamService; }
}
