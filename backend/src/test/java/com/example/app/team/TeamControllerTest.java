package com.example.app.team;

import com.example.app.auth.AccessInterceptor;
import com.example.app.auth.AuthController;
import com.example.app.auth.AuthExceptionHandler;
import com.example.app.auth.CurrentUser;
import com.example.app.auth.LoginService;
import com.example.app.user.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Tko smije koristiti timove i kako izgledaju greške validacije. */
class TeamControllerTest {

    private static final CurrentUser PARTICIPANT = new CurrentUser(3L, "Player One", "player1", "p1@example.com", Role.PARTICIPANT);
    private static final CurrentUser ORGANIZER = new CurrentUser(2L, "Organizer Test", "organizer", "org@example.com", Role.ORGANIZER);
    private static final TeamResponse TEAM = new TeamResponse(20L, "Kvizaši", 3L,
            List.of(new TeamResponse.Member(3L, "Player One", "player1")));

    private TeamService teamService;
    private MockMvc mvc;

    private static MockHttpSession sessionFor(long userId) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AuthController.SESSION_USER_ID, userId);
        return session;
    }

    @BeforeEach
    void setUp() {
        LoginService loginService = mock(LoginService.class);
        when(loginService.findActive(2L)).thenReturn(Optional.of(ORGANIZER));
        when(loginService.findActive(3L)).thenReturn(Optional.of(PARTICIPANT));

        teamService = mock(TeamService.class);
        when(teamService.create(any(), any())).thenReturn(TEAM);

        mvc = MockMvcBuilders.standaloneSetup(new TeamController(teamService))
                .addInterceptors(new AccessInterceptor(loginService, new ObjectMapper()))
                .setControllerAdvice(new AuthExceptionHandler())
                .build();
    }

    @Test
    void participantCanCreateTeam() throws Exception {
        mvc.perform(post("/api/teams").session(sessionFor(3))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Kvizaši\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.leaderId").value(3));
        verify(teamService).create(new CreateTeamRequest("Kvizaši"), PARTICIPANT);
    }

    @Test
    void teamNameIsRequired() throws Exception {
        mvc.perform(post("/api/teams").session(sessionFor(3))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("Naziv tima je obavezan"));
        verifyNoInteractions(teamService);
    }

    @Test
    void onlyLoggedInParticipantCanUseTeams() throws Exception {
        mvc.perform(get("/api/teams/mine")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/teams").session(sessionFor(2))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Kvizaši\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(teamService);
    }

    @Test
    void addAndRemoveMemberAreForwardedToService() throws Exception {
        when(teamService.addMember(eq(20L), any(), any())).thenReturn(TEAM);
        when(teamService.removeMember(20L, 5L, PARTICIPANT)).thenReturn(TEAM);

        mvc.perform(post("/api/teams/20/members").session(sessionFor(3))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"login\":\"ana\"}"))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/teams/20/members/5").session(sessionFor(3)))
                .andExpect(status().isOk());

        verify(teamService).addMember(20L, new AddMemberRequest("ana"), PARTICIPANT);
        verify(teamService).removeMember(20L, 5L, PARTICIPANT);
    }

    @Test
    void deleteTeamReturnsNoContent() throws Exception {
        mvc.perform(delete("/api/teams/20").session(sessionFor(3)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/teams/20").session(sessionFor(2)))
                .andExpect(status().isForbidden());
        verify(teamService).delete(20L, PARTICIPANT);
    }

    @Test
    void memberLoginIsRequired() throws Exception {
        mvc.perform(post("/api/teams/20/members").session(sessionFor(3))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"login\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.login").exists());
        verifyNoInteractions(teamService);
    }
}
