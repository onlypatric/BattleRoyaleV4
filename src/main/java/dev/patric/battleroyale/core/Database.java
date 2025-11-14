package dev.patric.battleroyale.core;

import org.jdbi.v3.core.Jdbi;

import java.io.File;

public class Database {
    private final File dbFile;
    private Jdbi jdbi;

    public Database(File dataFolder) {
        this.dbFile = new File(dataFolder, "battleroyale.db");
    }

    public void init() {
        String url = "jdbc:sqlite:" + dbFile.getAbsolutePath();
        this.jdbi = Jdbi.create(url);
        // Ensure directory exists
        dbFile.getParentFile().mkdirs();
        // Initialize tables (future use)
        jdbi.useHandle(h -> {
            h.execute("CREATE TABLE IF NOT EXISTS player_stats (" +
                    "uuid TEXT PRIMARY KEY, " +
                    "wins INTEGER NOT NULL DEFAULT 0, " +
                    "kills INTEGER NOT NULL DEFAULT 0, " +
                    "deaths INTEGER NOT NULL DEFAULT 0, " +
                    "elo INTEGER NOT NULL DEFAULT 1000, " +
                    "playtime_seconds INTEGER NOT NULL DEFAULT 0)"
            );
        });
    }

    public Jdbi jdbi() { return jdbi; }
}

