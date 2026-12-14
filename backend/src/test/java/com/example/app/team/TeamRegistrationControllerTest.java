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

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Tko smije prijaviti tim na kviz i kako izgleda greška validacije. */
class TeamRegistrationControllerTest {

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
        mvc = MockMvcBuilders.standaloneSetup(new TeamRegistrationController(registrationService))
                .addInterceptors(new AccessInterceptor(loginService, new ObjectMapper()))
                .setControllerAdvice(new AuthExceptionHandler())
                .build();
    }

    @Test
    void participantRegistersTeam() throws Exception {
        mvc.perform(post("/api/quizzes/10/registrations").session(sessionFor(3))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamId\":20}"))
                .andExpect(status().isCreated());
        verify(registrationService).register(10L, new RegisterTeamRequest(20L), PARTICIPANT);
    }

    @Test
    void teamIsRequired() throws Exception {
        mvc.perform(post("/api/quizzes/10/registrations").session(sessionFor(3))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.teamId").value("Odaberi tim"));
        verifyNoInteractions(registrationService);
    }

    @Test
    void organizerCannotRegisterTeams() throws Exception {
        mvc.perform(post("/api/quizzes/10/registrations").session(sessionFor(2))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamId\":20}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(registrationService);
    }

    @Test
    void organizerGetsRegisteredTeams() throws Exception {
        when(registrationService.registeredTeams(10L, ORGANIZER)).thenReturn(new RegisteredTeamsResponse(
                10L, "Kviz", "open", 1, 8, List.of(new RegisteredTeamsResponse.RegisteredTeam(
                        20L, "Kvizaši", "Player One", 3, null))));

        mvc.perform(get("/api/quizzes/10/registrations").session(sessionFor(2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registered").value(1))
                .andExpect(jsonPath("$.maxTeams").value(8))
                .andExpect(jsonPath("$.teams[0].memberCount").value(3));
    }

    @Test
    void participantCancelsRegistration() throws Exception {
        mvc.perform(delete("/api/quizzes/10/registrations/20").session(sessionFor(3)))
                .andExpect(status().isOk());
        verify(registrationService).cancel(10L, 20L, PARTICIPANT);
    }

    @Test
    void organizerCannotCancelRegistrations() throws Exception {
        mvc.perform(delete("/api/quizzes/10/registrations/20").session(sessionFor(2)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(registrationService);
    }

    @Test
    void participantCannotSeeRegisteredTeams() throws Exception {
        mvc.perform(get("/api/quizzes/10/registrations").session(sessionFor(3)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(registrationService);
    }
}
