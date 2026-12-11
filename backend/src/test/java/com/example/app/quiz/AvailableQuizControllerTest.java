package com.example.app.quiz;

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

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Dostupne kvizove vidi svaki prijavljeni korisnik, neprijavljeni ne. */
class AvailableQuizControllerTest {

    private static final CurrentUser PARTICIPANT = new CurrentUser(3L, "Player One", "player1", "p1@example.com", Role.PARTICIPANT);
    private static final AvailableQuizResponse QUIZ = new AvailableQuizResponse(1L, "Kviz", null,
            OffsetDateTime.now().plusDays(3), "Pub", Quiz.OPEN, "Organizer Test", 10, 3, 7, false);

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LoginService loginService = mock(LoginService.class);
        when(loginService.findActive(3L)).thenReturn(Optional.of(PARTICIPANT));
        AvailableQuizService service = mock(AvailableQuizService.class);
        when(service.list()).thenReturn(List.of(QUIZ));
        when(service.details(1L)).thenReturn(QUIZ);

        mvc = MockMvcBuilders.standaloneSetup(new AvailableQuizController(service))
                .addInterceptors(new AccessInterceptor(loginService, new ObjectMapper()))
                .setControllerAdvice(new AuthExceptionHandler())
                .build();
    }

    private static MockHttpSession participantSession() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AuthController.SESSION_USER_ID, 3L);
        return session;
    }

    @Test
    void participantSeesListWithFreeSpots() throws Exception {
        mvc.perform(get("/api/quizzes/available").session(participantSession()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Kviz"))
                .andExpect(jsonPath("$[0].freeSpots").value(7))
                .andExpect(jsonPath("$[0].full").value(false));
        mvc.perform(get("/api/quizzes/available/1").session(participantSession()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizerName").value("Organizer Test"));
    }

    @Test
    void notLoggedInGets401() throws Exception {
        mvc.perform(get("/api/quizzes/available")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/quizzes/available/1")).andExpect(status().isUnauthorized());
    }
}
