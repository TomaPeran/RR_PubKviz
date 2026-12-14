package com.example.app.user;

import com.example.app.auth.AccessInterceptor;
import com.example.app.auth.AuthController;
import com.example.app.auth.AuthExceptionHandler;
import com.example.app.auth.CurrentUser;
import com.example.app.auth.LoginService;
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

/** Popis svih korisnika vidi samo administrator. */
class AdminUserControllerTest {

    private static final CurrentUser ADMIN = new CurrentUser(1L, "Admin", "admin", "admin@example.com", Role.ADMINISTRATOR);
    private static final CurrentUser ORGANIZER = new CurrentUser(2L, "Organizer Test", "organizer", "org@example.com", Role.ORGANIZER);
    private static final CurrentUser PARTICIPANT = new CurrentUser(3L, "Player One", "player1", "p1@example.com", Role.PARTICIPANT);

    private UserService userService;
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
        userService = mock(UserService.class);
        mvc = MockMvcBuilders.standaloneSetup(new AdminUserController(userService))
                .addInterceptors(new AccessInterceptor(loginService, new ObjectMapper()))
                .setControllerAdvice(new AuthExceptionHandler())
                .build();
    }

    @Test
    void adminSeesAllUsers() throws Exception {
        when(userService.allUsers()).thenReturn(List.of(
                new UserSummaryResponse(3L, "Player One", "player1", "p1@example.com", Role.PARTICIPANT, false, null)));

        mvc.perform(get("/api/admin/users").session(sessionFor(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Player One"))
                .andExpect(jsonPath("$[0].email").value("p1@example.com"))
                .andExpect(jsonPath("$[0].role").value(Role.PARTICIPANT))
                .andExpect(jsonPath("$[0].active").value(false))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }

    @Test
    void adminDeactivatesAndActivates() throws Exception {
        mvc.perform(post("/api/admin/users/3/deactivate").session(sessionFor(1))).andExpect(status().isOk());
        mvc.perform(post("/api/admin/users/3/activate").session(sessionFor(1))).andExpect(status().isOk());

        verify(userService).setActive(3L, false, ADMIN);
        verify(userService).setActive(3L, true, ADMIN);
    }

    @Test
    void onlyAdminMayChangeAccountStatus() throws Exception {
        mvc.perform(post("/api/admin/users/3/deactivate")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/admin/users/3/deactivate").session(sessionFor(2))).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/users/2/activate").session(sessionFor(3))).andExpect(status().isForbidden());
        verifyNoInteractions(userService);
    }

    @Test
    void onlyAdminMayList() throws Exception {
        mvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/users").session(sessionFor(2))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/users").session(sessionFor(3))).andExpect(status().isForbidden());
        verifyNoInteractions(userService);
    }
}
