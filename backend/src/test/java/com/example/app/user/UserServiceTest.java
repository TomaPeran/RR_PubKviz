package com.example.app.user;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final UserService service = new UserService(users, mock(PasswordEncoder.class));

    @Test
    void allUsersShowRoleAndStatus() {
        User active = new User("Ana", "ana", "ana@example.com", "hash", new Role(Role.ORGANIZER));
        User blocked = new User("Ivo", "ivo", "ivo@example.com", "hash", new Role(Role.PARTICIPANT));
        blocked.setActive(false);
        when(users.findAllByOrderByNameAscIdAsc()).thenReturn(List.of(active, blocked));

        List<UserSummaryResponse> result = service.allUsers();

        assertThat(result).extracting(UserSummaryResponse::name, UserSummaryResponse::email,
                        UserSummaryResponse::role, UserSummaryResponse::active)
                .containsExactly(
                        tuple("Ana", "ana@example.com", Role.ORGANIZER, true),
                        tuple("Ivo", "ivo@example.com", Role.PARTICIPANT, false));
    }

    // ---- deaktivacija i ponovna aktivacija ----

    private static final CurrentUser ADMIN = new CurrentUser(1L, "Admin", "admin", "admin@example.com", Role.ADMINISTRATOR);

    private User ivo() {
        User ivo = new User("Ivo", "ivo", "ivo@example.com", "hash", new Role(Role.PARTICIPANT));
        when(users.findWithRoleById(5L)).thenReturn(Optional.of(ivo));
        return ivo;
    }

    @Test
    void adminDeactivatesAndReactivatesAccount() {
        User ivo = ivo();

        assertThat(service.setActive(5L, false, ADMIN).active()).isFalse();
        assertThat(ivo.isActive()).isFalse();

        assertThat(service.setActive(5L, true, ADMIN).active()).isTrue();
        assertThat(ivo.isActive()).isTrue();
    }

    @Test
    void adminCannotDeactivateOwnAccount() {
        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.setActive(1L, false, ADMIN));

        assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(e.getErrors()).isEqualTo(Map.of("form", UserService.OWN_ACCOUNT));
        verify(users, never()).findWithRoleById(any());
    }

    @Test
    void unknownUserIsNotFound() {
        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.setActive(99L, false, ADMIN));

        assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
