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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Tko smije dodavati pitanja i kako izgledaju greške validacije. */
class QuestionControllerTest {

    private static final CurrentUser ORGANIZER = new CurrentUser(2L, "Organizer Test", "organizer", "org@example.com", Role.ORGANIZER);
    private static final CurrentUser PARTICIPANT = new CurrentUser(3L, "Player One", "player1", "player1@example.com", Role.PARTICIPANT);
    private static final String VALID_BODY = """
            {"text":"Glavni grad Hrvatske?","answers":["Zagreb","Split","Rijeka","Osijek"],"correctAnswer":0,"categoryId":1}
            """;

    private QuestionService questionService;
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

        questionService = mock(QuestionService.class);
        when(questionService.add(eq(10L), any(), any())).thenReturn(new QuestionResponse(
                7L, 1L, "Glavni grad Hrvatske?", 1L, List.of("Zagreb", "Split", "Rijeka", "Osijek"), 0, 1L, "Geografija",
                Question.CHOICE, null, null));

        mvc = MockMvcBuilders.standaloneSetup(new QuestionController(questionService))
                .addInterceptors(new AccessInterceptor(loginService, new ObjectMapper()))
                .setControllerAdvice(new AuthExceptionHandler())
                .build();
    }

    @Test
    void organizerCanAddQuestion() throws Exception {
        mvc.perform(post("/api/quizzes/10/questions").session(sessionFor(2))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.answers.length()").value(4))
                .andExpect(jsonPath("$.correctAnswer").value(0));
        verify(questionService).add(eq(10L), eq(new QuestionRequest(
                "Glavni grad Hrvatske?", List.of("Zagreb", "Split", "Rijeka", "Osijek"), 0, 1L)), eq(ORGANIZER));
    }

    @Test
    void onlyLoggedInOrganizerCanUseQuestionEndpoints() throws Exception {
        mvc.perform(post("/api/quizzes/10/questions").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/quizzes/10/questions").session(sessionFor(3))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/quizzes/10/questions").session(sessionFor(3)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(questionService);
    }

    @Test
    void organizerCanEditAndDeleteQuestion() throws Exception {
        when(questionService.update(eq(10L), eq(7L), any(), any())).thenReturn(new QuestionResponse(
                7L, 1L, "Glavni grad Hrvatske?", 1L, List.of("Zagreb", "Split", "Rijeka", "Osijek"), 0, 1L, "Geografija",
                Question.CHOICE, null, Question.UNIVERSITY));

        mvc.perform(put("/api/quizzes/10/questions/7").session(sessionFor(2))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.difficulty").value("university"));
        mvc.perform(delete("/api/quizzes/10/questions/7").session(sessionFor(2)))
                .andExpect(status().isNoContent());

        verify(questionService).update(eq(10L), eq(7L), any(), eq(ORGANIZER));
        verify(questionService).delete(10L, 7L, ORGANIZER);
    }

    @Test
    void organizerCopiesQuestionIntoOwnQuiz() throws Exception {
        mvc.perform(post("/api/quizzes/10/questions/copy/50").session(sessionFor(2)))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/quizzes/10/questions/copy/50").session(sessionFor(3)))
                .andExpect(status().isForbidden());

        verify(questionService).copy(10L, 50L, ORGANIZER);
        verifyNoMoreInteractions(questionService);
    }

    @Test
    void participantCannotEditOrDeleteQuestions() throws Exception {
        mvc.perform(put("/api/quizzes/10/questions/7").session(sessionFor(3))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/quizzes/10/questions/7").session(sessionFor(3)))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/quizzes/10/questions/7"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(questionService);
    }

    @Test
    void invalidFieldsAreReportedPerField() throws Exception {
        String body = """
                {"text":"","answers":["Zagreb","","Rijeka","Osijek"]}
                """;

        mvc.perform(post("/api/quizzes/10/questions").session(sessionFor(2))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.text").value("Tekst pitanja je obavezan"))
                .andExpect(jsonPath("$.errors['answers[1]']").value("Odgovor je obavezan"))
                .andExpect(jsonPath("$.errors.correctAnswer").value("Označi točan odgovor"));
        verifyNoInteractions(questionService);
    }

    @Test
    void organizerCanAddTextQuestion() throws Exception {
        String body = """
                {"text":"Glavni grad Hrvatske?","type":"text","textAnswer":"Zagreb","categoryId":1}
                """;

        mvc.perform(post("/api/quizzes/10/questions").session(sessionFor(2))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        verify(questionService).add(eq(10L), eq(QuestionRequest.text("Glavni grad Hrvatske?", "Zagreb", 1L)),
                eq(ORGANIZER));
    }

    @Test
    void difficultyIsPassedToServiceAndUnknownOneIsRejected() throws Exception {
        String body = """
                {"text":"Glavni grad Hrvatske?","type":"text","textAnswer":"Zagreb","categoryId":1,"difficulty":"%s"}
                """;

        mvc.perform(post("/api/quizzes/10/questions").session(sessionFor(2))
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted("high_school")))
                .andExpect(status().isCreated());
        verify(questionService).add(eq(10L),
                eq(QuestionRequest.text("Glavni grad Hrvatske?", "Zagreb", 1L).withDifficulty(Question.HIGH_SCHOOL)),
                eq(ORGANIZER));

        mvc.perform(put("/api/quizzes/10/questions/7").session(sessionFor(2))
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted("doktorat")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.difficulty").value("Odaberi osnovnu školu, srednju školu ili fakultet"));
        verify(questionService, never()).update(any(), any(), any(), any());
    }

    @Test
    void textQuestionNeedsCorrectAnswerButNoOptions() throws Exception {
        String body = """
                {"text":"Glavni grad Hrvatske?","type":"text","textAnswer":" ","categoryId":1}
                """;

        mvc.perform(post("/api/quizzes/10/questions").session(sessionFor(2))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.textAnswer").value("Upiši točan odgovor"))
                .andExpect(jsonPath("$.errors.answers").doesNotExist())
                .andExpect(jsonPath("$.errors.correctAnswer").doesNotExist());
        verifyNoInteractions(questionService);
    }
}
