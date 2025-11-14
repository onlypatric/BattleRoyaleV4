package dev.patric.battleroyale.config;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class ConfigService {
    private final JavaPlugin plugin;
    private boolean autosaveEnabled;
    private int autosaveMinutes;
    private boolean backupsEnabled;
    private int backupRetention;

    public ConfigService(JavaPlugin plugin) {
        this.plugin = plugin;
        plugin.saveDefaultConfig();
        reload();
    }

    public void reload() {
        plugin.reloadConfig();
        FileConfiguration cfg = plugin.getConfig();
        autosaveEnabled = cfg.getBoolean("autosave.enabled", true);
        autosaveMinutes = Math.max(1, cfg.getInt("autosave.interval_minutes", 5));
        backupsEnabled = cfg.getBoolean("backups.enabled", true);
        backupRetention = Math.max(1, cfg.getInt("backups.retention", 5));
    }

    public boolean isAutosaveEnabled() { return autosaveEnabled; }
    public int getAutosaveMinutes() { return autosaveMinutes; }
    public boolean isBackupsEnabled() { return backupsEnabled; }
    public int getBackupRetention() { return backupRetention; }
}

