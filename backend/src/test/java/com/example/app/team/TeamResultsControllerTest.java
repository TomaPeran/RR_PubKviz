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
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Rezultati kvizova vidi samo sudionik, i to za svoje timove. */
class TeamResultsControllerTest {

    private static final CurrentUser PARTICIPANT = new CurrentUser(3L, "Player One", "player1", "p1@example.com", Role.PARTICIPANT);
    private static final CurrentUser ORGANIZER = new CurrentUser(2L, "Organizer Test", "organizer", "org@example.com", Role.ORGANIZER);

    private TeamRegistrationService registrationService;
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
        registrationService = mock(TeamRegistrationService.class);
        mvc = MockMvcBuilders.standaloneSetup(new TeamResultsController(registrationService))
                .addInterceptors(new AccessInterceptor(loginService, new ObjectMapper()))
                .setControllerAdvice(new AuthExceptionHandler())
                .build();
    }

    @Test
    void participantGetsResultsOfOwnTeams() throws Exception {
        when(registrationService.myResults(PARTICIPANT)).thenReturn(List.of(
                new TeamResultResponse(10L, "Pub kviz", null, "Pub", 20L, "Kvizaši", 2, new BigDecimal("7.5"))));

        mvc.perform(get("/api/teams/results").session(sessionFor(3)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].quizId").value(10))
                .andExpect(jsonPath("$[0].teamName").value("Kvizaši"))
                .andExpect(jsonPath("$[0].rank").value(2))
                .andExpect(jsonPath("$[0].total").value(7.5));
    }

    @Test
    void organizerAndAnonymousCannotSeeTeamResults() throws Exception {
        mvc.perform(get("/api/teams/results")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/teams/results").session(sessionFor(2))).andExpect(status().isForbidden());
        verifyNoInteractions(registrationService);
    }
}
