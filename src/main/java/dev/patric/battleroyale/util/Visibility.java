package dev.patric.battleroyale.util;

import dev.patric.battleroyale.core.Arena;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.UUID;

public final class Visibility {
    private Visibility() {}

    public static void hideSpectatorFromPlayers(Plugin plugin, Arena arena, Player spectator) {
        // potion invisibility (no particles)
        spectator.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, Integer.MAX_VALUE, 1, false, false));
        for (UUID id : arena.getPlayers()) {
            Player pl = Bukkit.getPlayer(id);
            if (pl != null && !pl.equals(spectator)) pl.hidePlayer(plugin, spectator);
        }
        // Hide nametag and disable collision via a scoreboard team
        var m = Bukkit.getScoreboardManager(); if (m != null) {
            var board = m.getMainScoreboard();
            org.bukkit.scoreboard.Team t = board.getTeam("br_spectators");
            if (t == null) t = board.registerNewTeam("br_spectators");
            t.setOption(org.bukkit.scoreboard.Team.Option.NAME_TAG_VISIBILITY, org.bukkit.scoreboard.Team.OptionStatus.NEVER);
            t.setOption(org.bukkit.scoreboard.Team.Option.COLLISION_RULE, org.bukkit.scoreboard.Team.OptionStatus.NEVER);
            if (!t.hasEntry(spectator.getName())) t.addEntry(spectator.getName());
        }
    }

    public static void showSpectatorToPlayers(Plugin plugin, Arena arena, Player spectator) {
        spectator.removePotionEffect(PotionEffectType.INVISIBILITY);
        for (UUID id : arena.getPlayers()) {
            Player pl = Bukkit.getPlayer(id);
            if (pl != null && !pl.equals(spectator)) pl.showPlayer(plugin, spectator);
        }
        var m = Bukkit.getScoreboardManager(); if (m != null) {
            var board = m.getMainScoreboard();
            org.bukkit.scoreboard.Team t = board.getTeam("br_spectators");
            if (t != null && t.hasEntry(spectator.getName())) t.removeEntry(spectator.getName());
        }
    }

    public static void hideAllSpectatorsForPlayer(Plugin plugin, Arena arena, Player player) {
        for (UUID sid : arena.getSpectators()) {
            Player spec = Bukkit.getPlayer(sid);
            if (spec != null && !spec.equals(player)) player.hidePlayer(plugin, spec);
        }
    }
}
