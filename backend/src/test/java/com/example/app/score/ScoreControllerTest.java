package com.example.app.score;

import com.example.app.auth.AccessInterceptor;
import com.example.app.auth.AuthController;
import com.example.app.auth.AuthExceptionHandler;
import com.example.app.auth.CurrentUser;
import com.example.app.auth.LoginService;
import com.example.app.user.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Tko smije unositi bodove i koje vrijednosti bodova se prihvaćaju. */
class ScoreControllerTest {

    private static final CurrentUser ORGANIZER = new CurrentUser(2L, "Organizer Test", "organizer", "org@example.com", Role.ORGANIZER);
    private static final CurrentUser PARTICIPANT = new CurrentUser(3L, "Player One", "player1", "p1@example.com", Role.PARTICIPANT);

    private ScoreService scoreService;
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
        scoreService = mock(ScoreService.class);
        when(scoreService.save(eq(10L), any(), eq(ORGANIZER))).thenReturn(new ScoreSheetResponse(10L, "Kviz", "in_progress",
                List.of(), List.of(new ScoreSheetResponse.TeamRow(
                        30L, "Kvizaši", Map.of(5L, new BigDecimal("2.5")), new BigDecimal("2.5"), 1))));
        mvc = MockMvcBuilders.standaloneSetup(new ScoreController(scoreService))
                .addInterceptors(new AccessInterceptor(loginService, new ObjectMapper()))
                .setControllerAdvice(new AuthExceptionHandler())
                .build();
    }

    private static String body(String points) {
        return "{\"registrationId\":30,\"questionId\":5,\"points\":" + points + "}";
    }

    @ParameterizedTest
    @CsvSource({"0", "2.5", "9999.99"})
    void organizerSavesNonNegativeNumbers(String points) throws Exception {
        mvc.perform(put("/api/quizzes/10/scores").session(sessionFor(2))
                        .contentType(MediaType.APPLICATION_JSON).content(body(points)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teams[0].total").value(2.5))
                .andExpect(jsonPath("$.teams[0].rank").value(1));
        verify(scoreService).save(10L, new ScoreRequest(30L, 5L, new BigDecimal(points)), ORGANIZER);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "-1     | Bodovi moraju biti broj veći ili jednak 0",
            "1.255  | Bodovi mogu imati najviše dvije decimale",
            "null   | Upiši bodove"})
    void invalidPointsAreRejected(String points, String message) throws Exception {
        mvc.perform(put("/api/quizzes/10/scores").session(sessionFor(2))
                        .contentType(MediaType.APPLICATION_JSON).content(body(points)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.points").value(message));
        verifyNoInteractions(scoreService);
    }

    @Test
    void textIsNotAcceptedAsPoints() throws Exception {
        mvc.perform(put("/api/quizzes/10/scores").session(sessionFor(2))
                        .contentType(MediaType.APPLICATION_JSON).content(body("\"puno\"")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(scoreService);
    }

    @Test
    void participantCannotEnterScores() throws Exception {
        mvc.perform(put("/api/quizzes/10/scores").session(sessionFor(3))
                        .contentType(MediaType.APPLICATION_JSON).content(body("1")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(scoreService);
    }

    @Test
    void participantSeesFinalStandings() throws Exception {
        when(scoreService.standings(10L)).thenReturn(new StandingsResponse(10L, "Kviz",
                List.of(new StandingsResponse.Place(1, "Kvizaši", new BigDecimal("12.5")))));

        mvc.perform(get("/api/quizzes/10/scores/standings").session(sessionFor(3)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.places[0].rank").value(1))
                .andExpect(jsonPath("$.places[0].total").value(12.5));
    }

    @Test
    void standingsRequireLogin() throws Exception {
        mvc.perform(get("/api/quizzes/10/scores/standings")).andExpect(status().isUnauthorized());
        verifyNoInteractions(scoreService);
    }
}
