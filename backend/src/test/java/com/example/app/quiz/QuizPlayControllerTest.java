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

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class QuizPlayControllerTest {

    private static final CurrentUser PARTICIPANT = new CurrentUser(3L, "Player One", "player1", "p1@example.com", Role.PARTICIPANT);

    private QuizPlayService playService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LoginService loginService = mock(LoginService.class);
        when(loginService.findActive(3L)).thenReturn(Optional.of(PARTICIPANT));
        playService = mock(QuizPlayService.class);
        mvc = MockMvcBuilders.standaloneSetup(new QuizPlayController(playService))
                .addInterceptors(new AccessInterceptor(loginService, new ObjectMapper()))
                .setControllerAdvice(new AuthExceptionHandler())
                .build();
    }

    @Test
    void participantGetsQuestionsWithoutCorrectAnswerField() throws Exception {
        when(playService.play(10L, PARTICIPANT)).thenReturn(new QuizPlayResponse(10L, "Kviz", false, List.of(
                new QuizPlayResponse.PlayQuestion(1L, 1L, "Glavni grad?", "Geografija", Question.CHOICE,
                        List.of("Zagreb", "Split", "Rijeka", "Osijek"), null, null, null))));
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AuthController.SESSION_USER_ID, 3L);

        mvc.perform(get("/api/quizzes/10/play").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizerView").value(false))
                .andExpect(jsonPath("$.questions[0].answers.length()").value(4))
                .andExpect(jsonPath("$.questions[0].correctAnswer").doesNotExist());
    }

    @Test
    void participantGetsMaskInsteadOfTextAnswer() throws Exception {
        when(playService.play(10L, PARTICIPANT)).thenReturn(new QuizPlayResponse(10L, "Kviz", false, List.of(
                new QuizPlayResponse.PlayQuestion(1L, 1L, "Glavni grad?", "Geografija", Question.TEXT,
                        null, null, "______", null))));

        mvc.perform(get("/api/quizzes/10/play").session(participantSession()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].answerMask").value("______"))
                .andExpect(jsonPath("$.questions[0].textAnswer").doesNotExist())
                .andExpect(jsonPath("$.questions[0].answers").doesNotExist());
    }

    @Test
    void participantChecksTypedAnswer() throws Exception {
        when(playService.check(10L, 1L, "zagreb", PARTICIPANT)).thenReturn(new AnswerCheckResponse(true));

        mvc.perform(post("/api/quizzes/10/play/1/check").session(participantSession())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"zagreb\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correct").value(true));
    }

    @Test
    void emptyAnswerIsRejected() throws Exception {
        mvc.perform(post("/api/quizzes/10/play/1/check").session(participantSession())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.answer").value("Upiši odgovor"));
        verifyNoInteractions(playService);
    }

    @Test
    void notLoggedInGets401() throws Exception {
        mvc.perform(get("/api/quizzes/10/play")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/quizzes/10/play/1/check")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answer\":\"zagreb\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(playService);
    }

    private static MockHttpSession participantSession() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AuthController.SESSION_USER_ID, 3L);
        return session;
    }
}
