package com.example.app.rolerequest;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Zahtjev šalje samo sudionik, a pregledava i odlučuje samo administrator. */
class RoleRequestControllerTest {

    private static final CurrentUser ADMIN = new CurrentUser(1L, "Admin", "admin", "admin@example.com", Role.ADMINISTRATOR);
    private static final CurrentUser ORGANIZER = new CurrentUser(2L, "Organizer Test", "organizer", "org@example.com", Role.ORGANIZER);
    private static final CurrentUser PARTICIPANT = new CurrentUser(3L, "Player One", "player1", "p1@example.com", Role.PARTICIPANT);
    private static final RoleRequestResponse PENDING = new RoleRequestResponse(7L, 3L, "Player One", "p1@example.com",
            Role.PARTICIPANT, RoleRequest.PENDING, null, null, null);

    private RoleRequestService service;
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
        service = mock(RoleRequestService.class);
        mvc = MockMvcBuilders.standaloneSetup(new RoleRequestController(service))
                .addInterceptors(new AccessInterceptor(loginService, new ObjectMapper()))
                .setControllerAdvice(new AuthExceptionHandler())
                .build();
    }

    @Test
    void participantSubmitsAndSeesOwnRequest() throws Exception {
        when(service.submit(PARTICIPANT)).thenReturn(PENDING);
        when(service.mine(PARTICIPANT)).thenReturn(Optional.of(PENDING));

        mvc.perform(post("/api/role-requests").session(sessionFor(3)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(RoleRequest.PENDING));
        mvc.perform(get("/api/role-requests/me").session(sessionFor(3)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7));
    }

    @Test
    void noRequestYetIsNoContent() throws Exception {
        when(service.mine(PARTICIPANT)).thenReturn(Optional.empty());

        mvc.perform(get("/api/role-requests/me").session(sessionFor(3))).andExpect(status().isNoContent());
    }

    @Test
    void approvedOrganizerStillSeesOwnRequest() throws Exception {
        when(service.mine(ORGANIZER)).thenReturn(Optional.empty());

        mvc.perform(get("/api/role-requests/me").session(sessionFor(2))).andExpect(status().isNoContent());
        mvc.perform(get("/api/role-requests/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyParticipantMaySubmit() throws Exception {
        mvc.perform(post("/api/role-requests")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/role-requests").session(sessionFor(2))).andExpect(status().isForbidden());
        mvc.perform(post("/api/role-requests").session(sessionFor(1))).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void adminListsAndDecides() throws Exception {
        when(service.all()).thenReturn(List.of(PENDING));

        mvc.perform(get("/api/admin/role-requests").session(sessionFor(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userEmail").value("p1@example.com"));
        mvc.perform(post("/api/admin/role-requests/7/approve").session(sessionFor(1))).andExpect(status().isOk());
        mvc.perform(post("/api/admin/role-requests/8/reject").session(sessionFor(1))).andExpect(status().isOk());

        verify(service).approve(7L, ADMIN);
        verify(service).reject(8L, ADMIN);
    }

    @Test
    void onlyAdminMayListOrDecide() throws Exception {
        mvc.perform(get("/api/admin/role-requests").session(sessionFor(2))).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/role-requests/7/approve").session(sessionFor(3))).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/role-requests/7/reject")).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }
}
