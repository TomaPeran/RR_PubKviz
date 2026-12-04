package com.example.app.auth;

import com.example.app.user.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Provjera pristupa na testnom controlleru s javnim, "samo prijavljeni" i ulogama zaštićenim endpointima. */
class AccessInterceptorTest {

    @RestController
    static class TestController {
        @GetMapping("/api/public") String open() { return "ok"; }

        @RequireRole
        @GetMapping("/api/any") String any(HttpServletRequest r) { return AccessInterceptor.currentUser(r).username(); }

        @RequireRole(Role.ORGANIZER)
        @GetMapping("/api/organizer") String organizer() { return "ok"; }

        @RequireRole(Role.ADMINISTRATOR)
        @GetMapping("/api/admin") String admin() { return "ok"; }
    }

    @RequireRole(Role.ADMINISTRATOR)
    @RestController
    static class AdminOnlyController {
        @GetMapping("/api/admin/class-level") String everything() { return "ok"; }
    }

    private LoginService loginService;
    private MockMvc mvc;

    private static CurrentUser user(long id, String role) {
        return new CurrentUser(id, "Test", "user" + id, "user" + id + "@example.com", role);
    }

    private static MockHttpSession sessionFor(long userId) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AuthController.SESSION_USER_ID, userId);
        return session;
    }

    @BeforeEach
    void setUp() {
        loginService = mock(LoginService.class);
        when(loginService.findActive(anyLong())).thenReturn(Optional.empty());
        when(loginService.findActive(1L)).thenReturn(Optional.of(user(1, Role.ADMINISTRATOR)));
        when(loginService.findActive(2L)).thenReturn(Optional.of(user(2, Role.ORGANIZER)));
        when(loginService.findActive(3L)).thenReturn(Optional.of(user(3, Role.PARTICIPANT)));

        mvc = MockMvcBuilders.standaloneSetup(new TestController(), new AdminOnlyController())
                .addInterceptors(new AccessInterceptor(loginService, new ObjectMapper()))
                .build();
    }

    @Test
    void publicEndpointNeedsNoLogin() throws Exception {
        mvc.perform(get("/api/public")).andExpect(status().isOk());
    }

    @Test
    void protectedEndpointWithoutLoginIs401() throws Exception {
        mvc.perform(get("/api/any"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errors.form").value(AccessInterceptor.NOT_LOGGED_IN));
        mvc.perform(get("/api/organizer")).andExpect(status().isUnauthorized());
    }

    @Test
    void anyLoggedInUserPassesAndControllerSeesWhoItIs() throws Exception {
        mvc.perform(get("/api/any").session(sessionFor(3))).andExpect(status().isOk())
                .andExpect(content().string("user3"));
    }

    @Test
    void organizerPagesAreOnlyForOrganizer() throws Exception {
        mvc.perform(get("/api/organizer").session(sessionFor(2))).andExpect(status().isOk());
        mvc.perform(get("/api/organizer").session(sessionFor(3)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errors.form").value(AccessInterceptor.FORBIDDEN));
        mvc.perform(get("/api/organizer").session(sessionFor(1))).andExpect(status().isForbidden());
    }

    @Test
    void administrationIsOnlyForAdministrator() throws Exception {
        mvc.perform(get("/api/admin").session(sessionFor(1))).andExpect(status().isOk());
        mvc.perform(get("/api/admin").session(sessionFor(2))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin").session(sessionFor(3))).andExpect(status().isForbidden());
    }

    @Test
    void annotationOnWholeControllerWorks() throws Exception {
        mvc.perform(get("/api/admin/class-level").session(sessionFor(1))).andExpect(status().isOk());
        mvc.perform(get("/api/admin/class-level").session(sessionFor(3))).andExpect(status().isForbidden());
    }

    @Test
    void deactivatedUserLosesAccessAndSession() throws Exception {
        MockHttpSession session = sessionFor(99); // korisnik više nije aktivan
        mvc.perform(get("/api/any").session(session)).andExpect(status().isUnauthorized());
        assertTrue(session.isInvalid());
    }
}
