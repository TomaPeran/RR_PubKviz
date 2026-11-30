package com.example.app.auth;

import com.example.app.user.Role;
import com.example.app.user.User;
import com.example.app.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class LoginServiceTest {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private UserRepository users;
    private LoginService service;
    private User ana;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        when(users.findWithRoleByEmailIgnoreCase(anyString())).thenReturn(Optional.empty());
        ana = new User("Ana Anić", "ana", "ana@example.com", encoder.encode("lozinka123"), new Role(Role.PARTICIPANT));
        when(users.findWithRoleByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.of(ana));
        service = new LoginService(users, encoder);
    }

    @Test
    void correctCredentialsLogIn() {
        CurrentUser user = service.login(new LoginRequest("ana@example.com", "lozinka123"));

        assertEquals("ana", user.username());
        assertEquals(Role.PARTICIPANT, user.role());
    }

    @Test
    void emailIsCaseInsensitiveAndTrimmed() {
        CurrentUser user = service.login(new LoginRequest("  Ana@Example.COM ", "lozinka123"));

        assertEquals("ana@example.com", user.email());
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveTheSameMessage() {
        FieldErrorsException wrongPassword = assertThrows(FieldErrorsException.class,
                () -> service.login(new LoginRequest("ana@example.com", "kriva-lozinka")));
        FieldErrorsException unknownEmail = assertThrows(FieldErrorsException.class,
                () -> service.login(new LoginRequest("nitko@example.com", "lozinka123")));

        Map<String, String> expected = Map.of("form", LoginService.BAD_CREDENTIALS);
        assertEquals(HttpStatus.UNAUTHORIZED, wrongPassword.getStatus());
        assertEquals(expected, wrongPassword.getErrors());
        assertEquals(HttpStatus.UNAUTHORIZED, unknownEmail.getStatus());
        assertEquals(expected, unknownEmail.getErrors());
    }

    @Test
    void deactivatedUserCannotLogIn() {
        ana.setActive(false);

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.login(new LoginRequest("ana@example.com", "lozinka123")));

        assertEquals(HttpStatus.FORBIDDEN, e.getStatus());
        assertEquals(Map.of("form", LoginService.DEACTIVATED), e.getErrors());
    }

    @Test
    void deactivatedUserWithWrongPasswordGetsTheGenericMessage() {
        ana.setActive(false);

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.login(new LoginRequest("ana@example.com", "kriva-lozinka")));

        assertEquals(Map.of("form", LoginService.BAD_CREDENTIALS), e.getErrors());
    }

    @Test
    void sessionUserIsDroppedOnceDeactivated() {
        when(users.findWithRoleById(7L)).thenReturn(Optional.of(ana));
        assertTrue(service.findActive(7L).isPresent());

        ana.setActive(false);
        assertTrue(service.findActive(7L).isEmpty());
    }
}
