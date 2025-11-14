package dev.patric.battleroyale.core;

import org.bukkit.Bukkit;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class TeamService {
    public static class Team {
        public final String name;
        public UUID leader;
        public final Set<UUID> members = new HashSet<>();
        public boolean friendlyFire = false;
        public Team(String name, UUID leader) {
            this.name = name;
            this.leader = leader;
            this.members.add(leader);
        }
    }

    private final Map<String, Team> teamsByName = new ConcurrentHashMap<>();
    private final Map<UUID, String> byMember = new ConcurrentHashMap<>();
    private final Map<UUID, String> invites = new ConcurrentHashMap<>(); // invitee -> teamName

    public static class TeamException extends RuntimeException {
        private final String key;
        private final Map<String, String> placeholders;

        public TeamException(String key) { this(key, Map.of()); }
        public TeamException(String key, Map<String, String> placeholders) {
            super(key);
            this.key = key;
            this.placeholders = placeholders;
        }

        public String key() { return key; }
        public Map<String, String> placeholders() { return placeholders; }
    }

    public Optional<Team> ofPlayer(UUID id) {
        String name = byMember.get(id);
        return name == null ? Optional.empty() : Optional.ofNullable(teamsByName.get(name));
    }

    public boolean sameTeam(UUID a, UUID b) {
        String ta = byMember.get(a);
        return ta != null && ta.equals(byMember.get(b));
    }

    public Team createTeam(UUID leader, String name) {
        String key = name.toLowerCase(Locale.ROOT);
        if (teamsByName.containsKey(key)) throw new TeamException("team_error_exists", Map.of("name", name));
        Team t = new Team(name, leader);
        teamsByName.put(key, t);
        byMember.put(leader, key);
        return t;
    }

    public void disband(UUID requester) {
        var t = ofPlayer(requester).orElseThrow(() -> new TeamException("team_error_not_in_team"));
        if (!t.leader.equals(requester)) throw new TeamException("team_error_only_leader");
        String key = byMember.get(requester);
        for (UUID m : new HashSet<>(t.members)) byMember.remove(m);
        teamsByName.remove(key);
    }

    public void leave(UUID member) {
        var t = ofPlayer(member).orElseThrow(() -> new TeamException("team_error_not_in_team"));
        t.members.remove(member);
        byMember.remove(member);
        // If leader leaves, transfer leadership or disband
        if (t.leader.equals(member)) {
            if (!t.members.isEmpty()) t.leader = t.members.iterator().next();
            else teamsByName.remove(t.name.toLowerCase(Locale.ROOT));
        }
    }

    public void kick(UUID requester, UUID target) {
        var t = ofPlayer(requester).orElseThrow(() -> new TeamException("team_error_not_in_team"));
        if (!t.leader.equals(requester)) throw new TeamException("team_error_only_leader");
        if (!t.members.contains(target)) throw new TeamException("team_error_target_not_in_team", Map.of("player", nameOf(target)));
        t.members.remove(target);
        byMember.remove(target);
    }

    public void invite(UUID requester, UUID target) {
        var t = ofPlayer(requester).orElseThrow(() -> new TeamException("team_error_not_in_team"));
        if (!t.leader.equals(requester)) throw new TeamException("team_error_only_leader");
        if (byMember.containsKey(target)) throw new TeamException("team_error_player_in_team", Map.of("player", nameOf(target)));
        invites.put(target, t.name.toLowerCase(Locale.ROOT));
    }

    public void join(UUID invitee, UUID inviter) {
        if (byMember.containsKey(invitee)) throw new TeamException("team_error_player_in_team", Map.of("player", "you"));
        String key = invites.get(invitee);
        var inviterTeam = ofPlayer(inviter).orElseThrow(() -> new TeamException("team_error_not_in_team"));
        if (key == null || !key.equals(inviterTeam.name.toLowerCase(Locale.ROOT))) throw new TeamException("team_error_no_invite");
        inviterTeam.members.add(invitee);
        byMember.put(invitee, key);
        invites.remove(invitee);
    }

    public void setFriendlyFire(UUID requester, boolean value) {
        var t = ofPlayer(requester).orElseThrow(() -> new TeamException("team_error_not_in_team"));
        if (!t.leader.equals(requester)) throw new TeamException("team_error_only_leader");
        t.friendlyFire = value;
    }

    public boolean isFriendlyFire(UUID a, UUID b) {
        var t = ofPlayer(a).orElse(null);
        if (t == null) return true; // not same team: irrelevant here
        if (!t.members.contains(b)) return true; // different teams
        return t.friendlyFire; // if same team, allow only if friendlyFire enabled
    }

    private String nameOf(UUID id) {
        if (Bukkit.getServer() == null) return id.toString().substring(0, 8);
        var off = Bukkit.getOfflinePlayer(id);
        String name = off != null ? off.getName() : null;
        return name != null ? name : id.toString().substring(0, 8);
    }
}
