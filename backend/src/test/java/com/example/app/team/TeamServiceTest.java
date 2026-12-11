package com.example.app.team;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.user.Role;
import com.example.app.user.User;
import com.example.app.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TeamServiceTest {

    private static final CurrentUser LEADER = new CurrentUser(3L, "Player One", "player1", "p1@example.com", Role.PARTICIPANT);
    private static final CurrentUser OTHER = new CurrentUser(4L, "Player Two", "player2", "p2@example.com", Role.PARTICIPANT);

    private TeamRepository teams;
    private UserRepository users;
    private User leaderEntity;
    private TeamService service;

    private static User user(long id, String name, String roleName, boolean active) {
        User u = mock(User.class);
        Role role = mock(Role.class);
        when(role.getName()).thenReturn(roleName);
        when(u.getId()).thenReturn(id);
        when(u.getName()).thenReturn(name);
        when(u.getUsername()).thenReturn(name.toLowerCase());
        when(u.getRole()).thenReturn(role);
        when(u.isActive()).thenReturn(active);
        return u;
    }

    @BeforeEach
    void setUp() {
        teams = mock(TeamRepository.class);
        users = mock(UserRepository.class);
        leaderEntity = user(3L, "Player One", Role.PARTICIPANT, true);
        when(users.getReferenceById(3L)).thenReturn(leaderEntity);
        when(teams.saveAndFlush(any(Team.class))).thenAnswer(inv -> inv.getArgument(0));
        service = new TeamService(teams, users);
    }

    private Team existingTeam() {
        Team team = new Team("Kvizaši", leaderEntity);
        when(teams.findById(20L)).thenReturn(Optional.of(team));
        return team;
    }

    private static void assertFailure(FieldErrorsException e, HttpStatus status, String field, String message) {
        assertEquals(status, e.getStatus());
        assertEquals(Map.of(field, message), e.getErrors());
    }

    // ---- kreiranje ----

    @Test
    void creatorBecomesLeaderAndFirstMember() {
        TeamResponse response = service.create(new CreateTeamRequest("  Kvizaši  "), LEADER);

        ArgumentCaptor<Team> captor = ArgumentCaptor.forClass(Team.class);
        verify(teams).saveAndFlush(captor.capture());
        Team saved = captor.getValue();
        assertEquals("Kvizaši", saved.getName());
        assertSame(leaderEntity, saved.getLeader());
        assertTrue(saved.hasMember(3L));
        assertEquals(3L, response.leaderId());
        assertEquals(List.of(3L), response.members().stream().map(TeamResponse.Member::id).toList());
    }

    @Test
    void nameMustBeUniqueIgnoringCase() {
        when(teams.existsByNameIgnoreCase("kvizaši")).thenReturn(true);

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.create(new CreateTeamRequest("kvizaši"), LEADER));

        assertFailure(e, HttpStatus.CONFLICT, "name", TeamService.NAME_TAKEN);
        verify(teams, never()).saveAndFlush(any());
    }

    @Test
    void nameTakenConcurrentlyIsReportedAsTaken() {
        when(teams.saveAndFlush(any(Team.class))).thenThrow(new DataIntegrityViolationException("uq_team_name_lower"));

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.create(new CreateTeamRequest("Kvizaši"), LEADER));

        assertFailure(e, HttpStatus.CONFLICT, "name", TeamService.NAME_TAKEN);
    }

    // ---- dodavanje članova ----

    @Test
    void leaderAddsRegisteredParticipantByUsername() {
        Team team = existingTeam();
        User ana = user(5L, "Ana", Role.PARTICIPANT, true);
        when(users.findWithRoleByUsernameIgnoreCase("ana")).thenReturn(Optional.of(ana));

        TeamResponse response = service.addMember(20L, new AddMemberRequest(" ana "), LEADER);

        assertTrue(team.hasMember(5L));
        assertEquals(List.of(3L, 5L), response.members().stream().map(TeamResponse.Member::id).toList());
        verify(teams).flush();
    }

    @Test
    void memberCanBeFoundByEmail() {
        Team team = existingTeam();
        User ana = user(5L, "Ana", Role.PARTICIPANT, true);
        when(users.findWithRoleByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.of(ana));

        service.addMember(20L, new AddMemberRequest("ana@example.com"), LEADER);

        assertTrue(team.hasMember(5L));
    }

    @Test
    void unknownOrDeactivatedUserCannotBeAdded() {
        existingTeam();
        User blocked = user(6L, "Blokiran", Role.PARTICIPANT, false);
        when(users.findWithRoleByUsernameIgnoreCase("blokiran")).thenReturn(Optional.of(blocked));

        FieldErrorsException unknown = assertThrows(FieldErrorsException.class,
                () -> service.addMember(20L, new AddMemberRequest("nitko"), LEADER));
        FieldErrorsException inactive = assertThrows(FieldErrorsException.class,
                () -> service.addMember(20L, new AddMemberRequest("blokiran"), LEADER));

        assertFailure(unknown, HttpStatus.NOT_FOUND, "login", TeamService.NO_SUCH_USER);
        assertFailure(inactive, HttpStatus.NOT_FOUND, "login", TeamService.NO_SUCH_USER);
    }

    @Test
    void onlyParticipantsCanBeMembers() {
        Team team = existingTeam();
        User organizer = user(2L, "Organizer", Role.ORGANIZER, true);
        when(users.findWithRoleByUsernameIgnoreCase("organizer")).thenReturn(Optional.of(organizer));

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.addMember(20L, new AddMemberRequest("organizer"), LEADER));

        assertFailure(e, HttpStatus.NOT_FOUND, "login", TeamService.NO_SUCH_USER);
        assertFalse(team.hasMember(2L));
    }

    @Test
    void memberAddedConcurrentlyIsReportedAsAlreadyMember() {
        existingTeam();
        User ana = user(5L, "Ana", Role.PARTICIPANT, true);
        when(users.findWithRoleByUsernameIgnoreCase("ana")).thenReturn(Optional.of(ana));
        doThrow(new DataIntegrityViolationException("team_member_pkey")).when(teams).flush();

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.addMember(20L, new AddMemberRequest("ana"), LEADER));

        assertFailure(e, HttpStatus.CONFLICT, "login", TeamService.ALREADY_MEMBER);
    }

    @Test
    void existingMemberCannotBeAddedTwice() {
        existingTeam();
        when(users.findWithRoleByUsernameIgnoreCase("player one")).thenReturn(Optional.of(leaderEntity));

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.addMember(20L, new AddMemberRequest("player one"), LEADER));

        assertFailure(e, HttpStatus.CONFLICT, "login", TeamService.ALREADY_MEMBER);
    }

    @Test
    void onlyLeaderCanChangeMembers() {
        Team team = existingTeam();
        User ana = user(5L, "Ana", Role.PARTICIPANT, true);
        team.addMember(ana);

        FieldErrorsException add = assertThrows(FieldErrorsException.class,
                () -> service.addMember(20L, new AddMemberRequest("ana"), OTHER));
        FieldErrorsException remove = assertThrows(FieldErrorsException.class,
                () -> service.removeMember(20L, 5L, OTHER));

        assertFailure(add, HttpStatus.FORBIDDEN, "form", TeamService.NOT_LEADER);
        assertFailure(remove, HttpStatus.FORBIDDEN, "form", TeamService.NOT_LEADER);
        assertTrue(team.hasMember(5L));
    }

    @Test
    void unknownTeamIsNotFound() {
        when(teams.findById(99L)).thenReturn(Optional.empty());

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.removeMember(99L, 5L, LEADER));

        assertFailure(e, HttpStatus.NOT_FOUND, "form", TeamService.NOT_FOUND);
    }

    // ---- brisanje tima ----

    @Test
    void leaderDeletesTeam() {
        Team team = existingTeam();

        service.delete(20L, LEADER);

        verify(teams).delete(team);
        verify(teams).flush();
    }

    @Test
    void onlyLeaderCanDeleteTeam() {
        existingTeam();

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.delete(20L, OTHER));

        assertFailure(e, HttpStatus.FORBIDDEN, "form", TeamService.NOT_LEADER);
        verify(teams, never()).delete(any());
    }

    @Test
    void teamRegisteredForQuizCannotBeDeleted() {
        existingTeam();
        doThrow(new DataIntegrityViolationException("team_registration_team_id_fkey")).when(teams).flush();

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.delete(20L, LEADER));

        assertFailure(e, HttpStatus.CONFLICT, "form", TeamService.HAS_REGISTRATIONS);
    }

    // ---- uklanjanje članova ----

    @Test
    void leaderRemovesMember() {
        Team team = existingTeam();
        team.addMember(user(5L, "Ana", Role.PARTICIPANT, true));

        TeamResponse response = service.removeMember(20L, 5L, LEADER);

        assertFalse(team.hasMember(5L));
        assertEquals(List.of(3L), response.members().stream().map(TeamResponse.Member::id).toList());
    }

    @Test
    void leaderCannotRemoveThemselves() {
        Team team = existingTeam();

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.removeMember(20L, 3L, LEADER));

        assertFailure(e, HttpStatus.CONFLICT, "form", TeamService.LEADER_STAYS);
        assertTrue(team.hasMember(3L));
    }

    @Test
    void removingNonMemberIsNotFound() {
        existingTeam();

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.removeMember(20L, 9L, LEADER));

        assertFailure(e, HttpStatus.NOT_FOUND, "form", TeamService.NOT_MEMBER);
    }
}
