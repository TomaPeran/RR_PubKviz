package com.example.app.live;

import com.example.app.auth.AccessInterceptor;
import com.example.app.auth.AuthController;
import com.example.app.auth.AuthExceptionHandler;
import com.example.app.auth.CurrentUser;
import com.example.app.auth.LoginService;
import com.example.app.live.LiveDtos.*;
import com.example.app.user.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Tko smije što: pridruživanje je javno, odgovaranje traži prijavu, QR kod i prezentacija organizatora. */
class LiveControllerTest {

    private static final CurrentUser ORGANIZER = new CurrentUser(2L, "Org", "org", "org@example.com", Role.ORGANIZER);
    private static final CurrentUser PARTICIPANT = new CurrentUser(3L, "Player", "p1", "p1@example.com", Role.PARTICIPANT);

    private LiveService live;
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
        live = mock(LiveService.class);
        mvc = MockMvcBuilders.standaloneSetup(new LiveController(live, loginService))
                .addInterceptors(new AccessInterceptor(loginService, new ObjectMapper()))
                .setControllerAdvice(new AuthExceptionHandler())
                .build();
    }

    @Test
    void joiningNeedsNoAccountAndLogsThePhoneIn() throws Exception {
        when(live.join(eq("ABC234"), any(), eq(Optional.empty())))
                .thenReturn(new LiveService.Joined(77L, new JoinResponse(10L, "Kviz", "Sove")));

        MvcResult result = mvc.perform(post("/api/join/ABC234")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamName\":\"Sove\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamName").value("Sove"))
                .andReturn();

        assertEquals(77L, result.getRequest().getSession().getAttribute(AuthController.SESSION_USER_ID));
    }

    @Test
    void teamNameIsRequired() throws Exception {
        mvc.perform(post("/api/join/ABC234").contentType(MediaType.APPLICATION_JSON).content("{\"teamName\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.teamName").value("Upiši naziv tima"));
        verifyNoInteractions(live);
    }

    @Test
    void joinInfoIsPublic() throws Exception {
        when(live.joinInfo("ABC234", Optional.empty())).thenReturn(
                new JoinInfoResponse(10L, "Kviz", null, "Faks", true, null, 4, null));
        mvc.perform(get("/api/join/ABC234")).andExpect(status().isOk()).andExpect(jsonPath("$.freeSpots").value(4));
    }

    @Test
    void answeringNeedsLogin() throws Exception {
        mvc.perform(get("/api/quizzes/10/live")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/quizzes/10/live/answer").contentType(MediaType.APPLICATION_JSON)
                .content("{\"questionId\":5,\"choice\":1}")).andExpect(status().isUnauthorized());

        mvc.perform(post("/api/quizzes/10/live/answer").session(sessionFor(3))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"questionId\":5,\"choice\":1}"))
                .andExpect(status().isOk());
        verify(live).answer(10L, new AnswerRequest(5L, 1, null), PARTICIPANT);
    }

    @Test
    void onlyOrganizerGetsQrCodeAndControlsPresentation() throws Exception {
        mvc.perform(post("/api/quizzes/10/join-code").session(sessionFor(3))).andExpect(status().isForbidden());
        mvc.perform(put("/api/quizzes/10/live/present").session(sessionFor(3))
                .contentType(MediaType.APPLICATION_JSON).content("{\"position\":1,\"revealed\":false}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/quizzes/10/live/stats").session(sessionFor(3))).andExpect(status().isForbidden());

        mvc.perform(post("/api/quizzes/10/join-code").session(sessionFor(2))).andExpect(status().isOk());
        mvc.perform(put("/api/quizzes/10/live/present").session(sessionFor(2))
                .contentType(MediaType.APPLICATION_JSON).content("{\"position\":1,\"revealed\":true}"))
                .andExpect(status().isOk());
        verify(live).present(10L, new PresentRequest(1L, true), ORGANIZER);
    }
}
