package dev.patric.battleroyale.core;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.jdbi.v3.core.Jdbi;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class StatsService {
    private final Jdbi jdbi;

    public StatsService(Database db) {
        this.jdbi = db.jdbi();
    }

    public void incrementWin(UUID player) {
        jdbi.useHandle(h -> {
            h.execute("INSERT INTO player_stats(uuid, wins) VALUES(?, 1) ON CONFLICT(uuid) DO UPDATE SET wins = wins + 1", player.toString());
        });
    }

    public void incrementKill(UUID player) {
        jdbi.useHandle(h -> {
            h.execute("INSERT INTO player_stats(uuid, kills) VALUES(?, 1) ON CONFLICT(uuid) DO UPDATE SET kills = kills + 1", player.toString());
        });
    }

    public void incrementDeath(UUID player) {
        jdbi.useHandle(h -> {
            h.execute("INSERT INTO player_stats(uuid, deaths) VALUES(?, 1) ON CONFLICT(uuid) DO UPDATE SET deaths = deaths + 1", player.toString());
        });
    }

    public void addPlaytime(UUID player, int seconds) {
        jdbi.useHandle(h -> {
            h.execute("INSERT INTO player_stats(uuid, playtime_seconds) VALUES(?, ?) ON CONFLICT(uuid) DO UPDATE SET playtime_seconds = playtime_seconds + ?", player.toString(), seconds, seconds);
        });
    }

    public void reset(UUID player) {
        jdbi.useHandle(h -> h.execute("DELETE FROM player_stats WHERE uuid = ?", player.toString()));
    }

    public void resetAll() {
        jdbi.useHandle(h -> h.execute("DELETE FROM player_stats"));
    }

    public void set(UUID player, String key, int value) {
        if (!List.of("wins","kills","deaths","elo","playtime_seconds").contains(key)) return;
        jdbi.useHandle(h -> h.execute("INSERT INTO player_stats(uuid,"+key+") VALUES(?, ?) ON CONFLICT(uuid) DO UPDATE SET "+key+" = ?", player.toString(), value, value));
    }

    public List<String> top(String metric, int limit) {
        if (!(metric.equalsIgnoreCase("wins") || metric.equalsIgnoreCase("kills") || metric.equalsIgnoreCase("deaths") || metric.equalsIgnoreCase("elo"))) {
            metric = "wins";
        }
        String sql = "SELECT uuid, "+metric+" AS v FROM player_stats ORDER BY v DESC LIMIT ?";
        return jdbi.withHandle(h -> h.createQuery(sql)
                .bind(0, Math.max(1, Math.min(limit, 50)))
                .map((rs, ctx) -> {
                    UUID id = UUID.fromString(rs.getString("uuid"));
                    int v = rs.getInt("v");
                    OfflinePlayer op = Bukkit.getOfflinePlayer(id);
                    String name = op.getName() != null ? op.getName() : id.toString().substring(0, 8);
                    return name + ": " + v;
                })
                .list());
    }

    public Record get(UUID player) {
        return jdbi.withHandle(h -> h.createQuery("SELECT wins,kills,deaths,elo,playtime_seconds FROM player_stats WHERE uuid=?")
                .bind(0, player.toString())
                .map((rs, ctx) -> new Record(
                        rs.getInt("wins"),
                        rs.getInt("kills"),
                        rs.getInt("deaths"),
                        rs.getInt("elo"),
                        rs.getInt("playtime_seconds")
                )).findOne().orElse(new Record(0,0,0,1000,0)));
    }

    public static class Record {
        public final int wins, kills, deaths, elo, playtimeSeconds;
        public Record(int wins, int kills, int deaths, int elo, int playtimeSeconds) {
            this.wins=wins; this.kills=kills; this.deaths=deaths; this.elo=elo; this.playtimeSeconds=playtimeSeconds;
        }
    }
}
