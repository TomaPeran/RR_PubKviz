package com.example.app.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Prijava kroz HTTP: sesija se stvara pri prijavi i vrijedi za sljedeće zahtjeve. */
class AuthSessionTest {

    private static final CurrentUser ANA = new CurrentUser(7L, "Ana Anić", "ana", "ana@example.com", "Participant");
    private static final String BODY = "{\"email\":\"ana@example.com\",\"password\":\"lozinka123\"}";

    private LoginService loginService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        loginService = mock(LoginService.class);
        mvc = MockMvcBuilders
                .standaloneSetup(new AuthController(mock(RegistrationService.class), loginService))
                .setControllerAdvice(new AuthExceptionHandler())
                .build();
    }

    @Test
    void loginStoresUserInSessionAndMeReturnsIt() throws Exception {
        when(loginService.login(any())).thenReturn(ANA);
        when(loginService.findActive(7L)).thenReturn(Optional.of(ANA));

        MvcResult login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ana"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        assertNotNull(session);
        assertEquals(7L, session.getAttribute(AuthController.SESSION_USER_ID));

        // "Osvježavanje stranice": novi zahtjev s istom sesijom (istim kolačićem).
        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ana Anić"));
    }

    @Test
    void meWithoutSessionIsUnauthorized() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void failedLoginCreatesNoSessionAndReturnsGenericMessage() throws Exception {
        when(loginService.login(any())).thenThrow(new FieldErrorsException(
                HttpStatus.UNAUTHORIZED, Map.of("form", LoginService.BAD_CREDENTIALS)));

        MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errors.form").value(LoginService.BAD_CREDENTIALS))
                .andReturn();

        assertNull(result.getRequest().getSession(false));
    }

    @Test
    void deactivatedWhileLoggedInEndsTheSession() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AuthController.SESSION_USER_ID, 7L);
        when(loginService.findActive(7L)).thenReturn(Optional.empty());

        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
        assertTrue(session.isInvalid());
    }

    @Test
    void emptyFieldsAreRejected() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
        verifyNoInteractions(loginService);
    }
}
