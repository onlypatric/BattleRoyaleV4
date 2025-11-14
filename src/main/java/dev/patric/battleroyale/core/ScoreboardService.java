package dev.patric.battleroyale.core;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import dev.patric.battleroyale.i18n.MessageService;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ScoreboardService {
    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private dev.patric.battleroyale.core.TeamService teams;
    private MessageService messages;
    // Per-player HUD preferences (override arena toggles)
    private final Map<UUID, Boolean> prefScoreboard = new HashMap<>();
    private final Map<UUID, Boolean> prefBossbar = new HashMap<>();
    private final Map<UUID, Boolean> prefActionbar = new HashMap<>();

    public void setTeams(dev.patric.battleroyale.core.TeamService teams) { this.teams = teams; }
    public void setMessages(MessageService messages) { this.messages = messages; }

    public void setScoreboardEnabled(UUID id, boolean on) {
        prefScoreboard.put(id, on);
        Player p = Bukkit.getPlayer(id);
        if (!on) { if (p != null) detach(p); }
        else if (p != null) attach(p);
    }
    public void setBossbarEnabled(UUID id, boolean on) {
        prefBossbar.put(id, on);
        Player p = Bukkit.getPlayer(id);
        if (!on) {
            if (p != null) { var bar=bars.remove(id); if (bar!=null) p.hideBossBar(bar);} }
    }
    public void setActionbarEnabled(UUID id, boolean on) { prefActionbar.put(id, on); }
    public boolean isScoreboardEnabled(UUID id) { return prefScoreboard.getOrDefault(id, true); }
    public boolean isBossbarEnabled(UUID id) { return prefBossbar.getOrDefault(id, true); }
    public boolean isActionbarEnabled(UUID id) { return prefActionbar.getOrDefault(id, true); }

    public void attach(Player p) {
        if (boards.containsKey(p.getUniqueId())) return;
        ScoreboardManager m = Bukkit.getScoreboardManager();
        if (m == null) return;
        Scoreboard b = m.getNewScoreboard();
        Objective o = b.registerNewObjective("br", "dummy", "Battle Royale");
        o.setDisplaySlot(DisplaySlot.SIDEBAR);
        p.setScoreboard(b);
        boards.put(p.getUniqueId(), b);
    }

    public void updateLobby(Player p, int seconds, int players, int minPlayers, boolean queueOpen, boolean showBossbar, boolean teamsAllowed) {
        if (!isScoreboardEnabled(p.getUniqueId())) return;
        var b = boards.get(p.getUniqueId()); if (b == null) return;
        var o = b.getObjective(DisplaySlot.SIDEBAR); if (o == null) return;
        set(o, 7, "State: Lobby");
        set(o, 6, "Players: "+players+"/"+minPlayers);
        set(o, 5, "Starting in: "+seconds+"s");
        set(o, 4, "Queue: "+(queueOpen?"Open":"Closed"));
        var teamLine = teamLine(p.getUniqueId(), teamsAllowed);
        if (teamLine != null) set(o, 3, teamLine);
        var prompt = teamPrompt(p.getUniqueId(), teamsAllowed);
        if (prompt != null) set(o, 2, prompt);
        if (showBossbar && isBossbarEnabled(p.getUniqueId())) {
            BossBar bar = bars.computeIfAbsent(p.getUniqueId(), id -> BossBar.bossBar(Component.text("Lobby"), 0f, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS));
            float total = Math.max(1, seconds);
            bar.name(Component.text("Starting in "+seconds+"s"));
            bar.progress(Math.max(0f, Math.min(1f, 1f - (seconds/total))));
            p.showBossBar(bar);
        } else {
            var bar = bars.remove(p.getUniqueId()); if (bar != null) p.hideBossBar(bar);
        }
        // Team overlay for viewer
        applyViewerTeamOverlay(p);
    }

    public void updateRunning(Player p, int alive, int stepIndex, int nextDropSeconds, boolean showBossbar, boolean teamsAllowed) {
        if (!isScoreboardEnabled(p.getUniqueId())) return;
        var b = boards.get(p.getUniqueId()); if (b == null) return;
        var o = b.getObjective(DisplaySlot.SIDEBAR); if (o == null) return;
        set(o, 7, "State: Running");
        set(o, 6, "Alive: "+alive);
        set(o, 5, "Step: "+(stepIndex+1));
        if (nextDropSeconds >= 0) set(o, 4, "Next drop: "+nextDropSeconds+"s");
        if (showBossbar && isBossbarEnabled(p.getUniqueId())) {
            BossBar bar = bars.computeIfAbsent(p.getUniqueId(), id -> BossBar.bossBar(Component.text("Running"), 0f, BossBar.Color.RED, BossBar.Overlay.PROGRESS));
            bar.name(Component.text("Step "+(stepIndex+1)+(nextDropSeconds>=0?" • Drop "+nextDropSeconds+"s":"")));
            if (nextDropSeconds >= 0) {
                int cap = Math.max(1, nextDropSeconds);
                bar.progress(Math.max(0f, Math.min(1f, 1f - (nextDropSeconds/(float)cap))));
            }
            p.showBossBar(bar);
        } else {
            var bar = bars.remove(p.getUniqueId()); if (bar != null) p.hideBossBar(bar);
        }
        var teamLine = teamLine(p.getUniqueId(), teamsAllowed);
        if (teamLine != null) set(o, 3, teamLine);
        var prompt = teamPrompt(p.getUniqueId(), teamsAllowed);
        if (prompt != null) set(o, 2, prompt);
        // Team overlay for viewer
        applyViewerTeamOverlay(p);
    }

    public void updateSpectator(Player p, Arena arena) {
        if (!isScoreboardEnabled(p.getUniqueId())) return;
        attach(p);
        var b = boards.get(p.getUniqueId()); if (b == null) return;
        var o = b.getObjective(DisplaySlot.SIDEBAR); if (o == null) return;
        set(o, 7, "State: Spectating");
        set(o, 6, "Arena: "+arena.getName());
        set(o, 5, "Players: "+arena.getPlayers().size());
        set(o, 4, "Spectators: "+arena.getSpectators().size());
        var teamLine = teamLine(p.getUniqueId(), arena.isTeamsAllowed());
        if (teamLine != null) set(o, 3, teamLine);
        var prompt = teamPrompt(p.getUniqueId(), arena.isTeamsAllowed());
        if (prompt != null) set(o, 2, prompt);
        applyViewerTeamOverlay(p);
    }

    public void detach(Player p) {
        var sb = boards.remove(p.getUniqueId());
        if (sb != null) {
            p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
        var bar = bars.remove(p.getUniqueId());
        if (bar != null) p.hideBossBar(bar);
    }

    private void set(Objective o, int score, String line) {
        Score s = o.getScore(line);
        s.setScore(score);
    }

    private String teamLine(UUID playerId, boolean teamsAllowed) {
        if (messages == null) return null;
        if (!teamsAllowed) return messages.legacy("hud_team_line_disabled");
        String value = "Solo";
        if (teams != null) {
            var ot = teams.ofPlayer(playerId);
            if (ot.isPresent()) value = ot.get().name;
        }
        return messages.legacy("hud_team_line", java.util.Map.of("team", value));
    }

    private String teamPrompt(UUID playerId, boolean teamsAllowed) {
        if (messages == null) return null;
        if (!teamsAllowed) return messages.legacy("hud_team_prompt_disabled");
        if (teams == null || teams.ofPlayer(playerId).isEmpty()) {
            return messages.legacy("hud_team_prompt_join");
        }
        var team = teams.ofPlayer(playerId).orElse(null);
        return team == null ? messages.legacy("hud_team_prompt_join") :
                messages.legacy("hud_team_prompt_member", java.util.Map.of("team", team.name));
    }

    // Lightweight per-viewer team overlay: highlights viewer's own team with a green prefix
    private void applyViewerTeamOverlay(Player viewer) {
        try {
            var board = boards.get(viewer.getUniqueId()); if (board == null) return;
            // Recreate or fetch the overlay team
            var teamName = "br_selfteam";
            org.bukkit.scoreboard.Team t = board.getTeam(teamName);
            if (t == null) t = board.registerNewTeam(teamName);
            t.setPrefix(org.bukkit.ChatColor.GREEN.toString());
            // Clear entries then add online teammates if any via TeamService through plugin lookup
            for (String e : new java.util.HashSet<>(t.getEntries())) t.removeEntry(e);
            if (teams != null) {
                var ot = teams.ofPlayer(viewer.getUniqueId());
                if (ot.isPresent()) {
                    for (java.util.UUID id : ot.get().members) {
                        var pl = org.bukkit.Bukkit.getPlayer(id);
                        if (pl != null) t.addEntry(pl.getName());
                    }
                }
            }
        } catch (Throwable ignored) {}
    }
}
