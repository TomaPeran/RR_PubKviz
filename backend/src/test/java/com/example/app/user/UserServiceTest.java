package com.example.app.user;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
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
}
