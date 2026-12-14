package com.example.app.quiz;

import com.example.app.auth.AccessInterceptor;
import com.example.app.auth.AuthController;
import com.example.app.auth.AuthExceptionHandler;
import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.auth.LoginService;
import com.example.app.user.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Tko smije kreirati kviz i kako izgledaju greške validacije. */
class QuizControllerTest {

    private static final CurrentUser ORGANIZER = new CurrentUser(2L, "Organizer Test", "organizer", "org@example.com", Role.ORGANIZER);
    private static final CurrentUser PARTICIPANT = new CurrentUser(3L, "Player One", "player1", "player1@example.com", Role.PARTICIPANT);
    private static final CurrentUser ADMIN = new CurrentUser(1L, "Admin Test", "admin", "admin@example.com", Role.ADMINISTRATOR);

    private QuizService quizService;
    private MockMvc mvc;
    private String validBody;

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

        quizService = mock(QuizService.class);
        when(quizService.create(any(), any())).thenReturn(new QuizResponse(
                10L, "Kviz", null, OffsetDateTime.now().plusDays(7), "Pub", 8L, Quiz.OPEN, 2L, OffsetDateTime.now()));

        when(quizService.cancel(eq(10L), any())).thenReturn(new QuizResponse(
                10L, "Kviz", null, OffsetDateTime.now().plusDays(7), "Pub", 8L, Quiz.CANCELLED, 2L, OffsetDateTime.now()));

        mvc = MockMvcBuilders.standaloneSetup(new QuizController(quizService))
                .addInterceptors(new AccessInterceptor(loginService, new ObjectMapper()))
                .setControllerAdvice(new AuthExceptionHandler())
                .build();

        validBody = """
                {"name":"Kviz","description":"","startsAt":"%s","location":"Pub","maxTeams":8}
                """.formatted(OffsetDateTime.now().plusDays(7));
    }

    @Test
    void organizerCanCreateQuiz() throws Exception {
        mvc.perform(post("/api/quizzes").session(sessionFor(2)).contentType(MediaType.APPLICATION_JSON).content(validBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("open"))
                .andExpect(jsonPath("$.organizerId").value(2));
        verify(quizService).create(any(), eq(ORGANIZER));
    }

    @Test
    void notLoggedInGets401() throws Exception {
        mvc.perform(post("/api/quizzes").contentType(MediaType.APPLICATION_JSON).content(validBody))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(quizService);
    }

    @Test
    void participantAndAdministratorCannotCreateQuiz() throws Exception {
        mvc.perform(post("/api/quizzes").session(sessionFor(3)).contentType(MediaType.APPLICATION_JSON).content(validBody))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/quizzes").session(sessionFor(1)).contentType(MediaType.APPLICATION_JSON).content(validBody))
                .andExpect(status().isForbidden());
        verifyNoInteractions(quizService);
    }

    @Test
    void invalidFieldsAreReportedPerField() throws Exception {
        String body = """
                {"name":"","startsAt":"%s","location":"","maxTeams":0}
                """.formatted(OffsetDateTime.now().minusDays(1));

        mvc.perform(post("/api/quizzes").session(sessionFor(2)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("Naziv je obavezan"))
                .andExpect(jsonPath("$.errors.startsAt").value("Datum i vrijeme ne mogu biti u prošlosti"))
                .andExpect(jsonPath("$.errors.location").value("Lokacija je obavezna"))
                .andExpect(jsonPath("$.errors.maxTeams").exists());
        verifyNoInteractions(quizService);
    }

    // ---- uređivanje kviza ----

    @Test
    void organizerCanEditQuiz() throws Exception {
        when(quizService.update(eq(10L), any(), any())).thenReturn(new QuizResponse(
                10L, "Novi", null, OffsetDateTime.now().plusDays(7), "Pub", 8L, Quiz.OPEN, 2L, OffsetDateTime.now()));

        mvc.perform(put("/api/quizzes/10").session(sessionFor(2)).contentType(MediaType.APPLICATION_JSON).content(validBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Novi"));
        verify(quizService).update(eq(10L), any(), eq(ORGANIZER));
    }

    @Test
    void editRequiresLoginAndOrganizerRole() throws Exception {
        mvc.perform(put("/api/quizzes/10").contentType(MediaType.APPLICATION_JSON).content(validBody))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/quizzes/10").session(sessionFor(3)).contentType(MediaType.APPLICATION_JSON).content(validBody))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/quizzes/10").session(sessionFor(1)))
                .andExpect(status().isForbidden());
        verify(quizService, never()).update(any(), any(), any());
        verify(quizService, never()).get(any(), any());
    }

    @Test
    void editValidatesFieldsLikeCreate() throws Exception {
        String body = """
                {"name":"","startsAt":"%s","location":"Pub","maxTeams":8}
                """.formatted(OffsetDateTime.now().minusDays(1));

        mvc.perform(put("/api/quizzes/10").session(sessionFor(2)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("Naziv je obavezan"))
                .andExpect(jsonPath("$.errors.startsAt").exists());
        verify(quizService, never()).update(any(), any(), any());
    }

    @Test
    void editOfFinishedQuizIsReportedAsFormError() throws Exception {
        when(quizService.update(eq(11L), any(), any())).thenThrow(new FieldErrorsException(
                HttpStatus.CONFLICT, Map.of("form", QuizService.NOT_EDITABLE)));

        mvc.perform(put("/api/quizzes/11").session(sessionFor(2)).contentType(MediaType.APPLICATION_JSON).content(validBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.form").value(QuizService.NOT_EDITABLE));
    }

    // ---- otkazivanje kviza ----

    @Test
    void organizerCanCancelQuiz() throws Exception {
        mvc.perform(post("/api/quizzes/10/cancel").session(sessionFor(2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("cancelled"));
        verify(quizService).cancel(10L, ORGANIZER);
    }

    @Test
    void cancelRequiresLoginAndOrganizerRole() throws Exception {
        mvc.perform(post("/api/quizzes/10/cancel")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/quizzes/10/cancel").session(sessionFor(3))).andExpect(status().isForbidden());
        mvc.perform(post("/api/quizzes/10/cancel").session(sessionFor(1))).andExpect(status().isForbidden());
        verify(quizService, never()).cancel(any(), any());
    }

    @Test
    void cancelFailureIsReportedAsFormError() throws Exception {
        when(quizService.cancel(eq(11L), any())).thenThrow(new FieldErrorsException(
                HttpStatus.CONFLICT, Map.of("form", "Kviz je već otkazan")));

        mvc.perform(post("/api/quizzes/11/cancel").session(sessionFor(2)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.form").value("Kviz je već otkazan"));
    }

    @Test
    void organizerCanStartQuiz() throws Exception {
        when(quizService.start(eq(10L), any())).thenReturn(new QuizResponse(
                10L, "Kviz", null, OffsetDateTime.now().plusDays(7), "Pub", 8L, Quiz.IN_PROGRESS, 2L, OffsetDateTime.now()));

        mvc.perform(post("/api/quizzes/10/start").session(sessionFor(2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("in_progress"));
        verify(quizService).start(10L, ORGANIZER);
    }

    @Test
    void startRequiresLoginAndOrganizerRole() throws Exception {
        mvc.perform(post("/api/quizzes/10/start")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/quizzes/10/start").session(sessionFor(3))).andExpect(status().isForbidden());
        mvc.perform(post("/api/quizzes/10/start").session(sessionFor(1))).andExpect(status().isForbidden());
        verify(quizService, never()).start(any(), any());
    }

    @Test
    void organizerCanFinishQuiz() throws Exception {
        when(quizService.finish(eq(10L), any())).thenReturn(new QuizResponse(
                10L, "Kviz", null, OffsetDateTime.now().minusHours(1), "Pub", 8L, Quiz.FINISHED, 2L, OffsetDateTime.now()));

        mvc.perform(post("/api/quizzes/10/finish").session(sessionFor(2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("finished"));
        verify(quizService).finish(10L, ORGANIZER);
    }

    @Test
    void finishRequiresOrganizerRole() throws Exception {
        mvc.perform(post("/api/quizzes/10/finish")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/quizzes/10/finish").session(sessionFor(3))).andExpect(status().isForbidden());
        verify(quizService, never()).finish(any(), any());
    }
}
