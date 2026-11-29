package com.example.app.auth;

import com.example.app.user.Role;
import com.example.app.user.RoleRepository;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RegistrationServiceTest {

    private UserRepository users;
    private RoleRepository roles;
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private RegistrationService service;

    private static RegisterRequest request(String password, String confirm) {
        return new RegisterRequest("Ana Anić", " ana ", " Ana@Example.COM ", password, confirm);
    }

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        roles = mock(RoleRepository.class);
        when(roles.findByName(Role.PARTICIPANT)).thenReturn(Optional.of(new Role(Role.PARTICIPANT)));
        when(users.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        service = new RegistrationService(users, roles, encoder);
    }

    @Test
    void newUserGetsParticipantRoleAndHashedPassword() {
        User saved = service.register(request("lozinka123", "lozinka123"));

        assertEquals(Role.PARTICIPANT, saved.getRole().getName());
        assertNotEquals("lozinka123", saved.getPasswordHash());
        assertTrue(saved.getPasswordHash().startsWith("$2"));
        assertTrue(encoder.matches("lozinka123", saved.getPasswordHash()));
        assertTrue(saved.isActive());
    }

    @Test
    void emailIsLowercasedAndUsernameTrimmed() {
        User saved = service.register(request("lozinka123", "lozinka123"));

        assertEquals("ana@example.com", saved.getEmail());
        assertEquals("ana", saved.getUsername());
    }

    @Test
    void takenEmailAndUsernameAreReportedPerField() {
        when(users.existsByEmailIgnoreCase("ana@example.com")).thenReturn(true);
        when(users.existsByUsernameIgnoreCase("ana")).thenReturn(true);

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.register(request("lozinka123", "lozinka123")));

        assertEquals(HttpStatus.CONFLICT, e.getStatus());
        assertEquals(Map.of("email", RegistrationService.EMAIL_TAKEN,
                            "username", RegistrationService.USERNAME_TAKEN), e.getErrors());
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void mismatchedPasswordsAreRejected() {
        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.register(request("lozinka123", "lozinka124")));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
        assertEquals(Map.of("confirmPassword", RegistrationService.PASSWORDS_DIFFER), e.getErrors());
        verify(users, never()).saveAndFlush(any());
    }
}
