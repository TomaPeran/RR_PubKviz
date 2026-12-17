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

import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Popis svih kvizova vidi samo administrator. */
class AdminQuizControllerTest {

    private static final CurrentUser ADMIN = new CurrentUser(1L, "Admin", "admin", "admin@example.com", Role.ADMINISTRATOR);
    private static final CurrentUser ORGANIZER = new CurrentUser(2L, "Organizer Test", "organizer", "org@example.com", Role.ORGANIZER);
    private static final CurrentUser PARTICIPANT = new CurrentUser(3L, "Player One", "player1", "p1@example.com", Role.PARTICIPANT);

    private AdminQuizService service;
    private MockMvc mvc;

    private static MockHttpSession sessionFor(long userId) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AuthController.SESSION_USER_ID, userId);
        return session;
    }

    @BeforeEach
    void setUp() {
        LoginService loginService = mock(LoginService.class);
        when(loginService.findActive(1L)).thenReturn(Optional.of(ADMIN));
        when(loginService.findActive(2L)).thenReturn(Optional.of(ORGANIZER));
        when(loginService.findActive(3L)).thenReturn(Optional.of(PARTICIPANT));
        service = mock(AdminQuizService.class);
        mvc = MockMvcBuilders.standaloneSetup(new AdminQuizController(service))
                .addInterceptors(new AccessInterceptor(loginService, new ObjectMapper()))
                .setControllerAdvice(new AuthExceptionHandler())
                .build();
    }

    @Test
    void adminFiltersByStatus() throws Exception {
        when(service.all(Quiz.FINISHED)).thenReturn(List.of(
                new AdminQuizResponse(10L, "Pub kviz", "Ana Org", "ana@example.com", null, "Pub", Quiz.FINISHED)));

        mvc.perform(get("/api/admin/quizzes").param("status", Quiz.FINISHED).session(sessionFor(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].organizerName").value("Ana Org"))
                .andExpect(jsonPath("$[0].status").value(Quiz.FINISHED));
    }

    @Test
    void withoutStatusListsAll() throws Exception {
        mvc.perform(get("/api/admin/quizzes").session(sessionFor(1))).andExpect(status().isOk());

        verify(service).all(null);
    }

    @Test
    void onlyAdminMayList() throws Exception {
        mvc.perform(get("/api/admin/quizzes")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/quizzes").session(sessionFor(2))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/quizzes").session(sessionFor(3))).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }
}
