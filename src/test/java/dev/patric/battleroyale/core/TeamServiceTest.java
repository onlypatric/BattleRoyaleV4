package dev.patric.battleroyale.core;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TeamServiceTest {
    private TeamService service;

    @BeforeEach
    void setUp() {
        service = new TeamService();
    }

    @Test
    void createTeamRegistersLeader() {
        UUID leader = UUID.randomUUID();
        TeamService.Team team = service.createTeam(leader, "Alpha");

        assertTrue(team.members.contains(leader), "Leader should be part of the team");
        assertTrue(service.sameTeam(leader, leader));
        assertThrows(TeamService.TeamException.class, () -> service.createTeam(UUID.randomUUID(), "Alpha"));
    }

    @Test
    void inviteAndJoinAddsMember() {
        UUID leader = UUID.randomUUID();
        UUID target = UUID.randomUUID();
        service.createTeam(leader, "Alpha");

        service.invite(leader, target);
        service.join(target, leader);

        assertTrue(service.sameTeam(leader, target));
    }

    @Test
    void friendlyFireRespectsToggle() {
        UUID leader = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        service.createTeam(leader, "Alpha");
        service.invite(leader, member);
        service.join(member, leader);

        assertFalse(service.isFriendlyFire(leader, member));
        service.setFriendlyFire(leader, true);
        assertTrue(service.isFriendlyFire(leader, member));
    }
}
