
package com.example.app.user;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UserSummaryResponse> allUsers() {
        return userRepository.findAllByOrderByNameAscIdAsc().stream()
            .map(UserSummaryResponse::from)
            .toList();
    }

    @Transactional
    public CurrentUser updateProfile(Long userId, UpdateProfileRequest request) {

        User user = userRepository.findWithRoleById(userId)
            .orElseThrow(() -> new FieldErrorsException(
                HttpStatus.UNAUTHORIZED,
                Map.of("form", "Korisnik ne postoji")
            ));

        if (!user.isActive()) {
            throw new FieldErrorsException(
                HttpStatus.FORBIDDEN,
                Map.of("form", "Korisnički račun nije aktivan")
            );
        }

        if (userRepository.existsByEmailIgnoreCaseAndIdNot(
                request.email(), userId)) {
            throw new FieldErrorsException(
                HttpStatus.CONFLICT,
                Map.of("email", "E-mail je već registriran")
            );
        }

        if (userRepository.existsByUsernameIgnoreCaseAndIdNot(
                request.username(), userId)) {
            throw new FieldErrorsException(
                HttpStatus.CONFLICT,
                Map.of("username", "Korisničko ime je zauzeto")
            );
        }

        user.setName(request.name().trim());
        user.setUsername(request.username().trim());
        user.setEmail(request.email().trim());

        userRepository.save(user);

        return CurrentUser.from(user);
    }

    @Transactional
    public void changePassword(
        Long userId,
        ChangePasswordRequest request
    ) {

        User user = userRepository.findWithRoleById(userId)
            .orElseThrow(() -> new FieldErrorsException(
                HttpStatus.UNAUTHORIZED,
                Map.of("form", "Korisnik ne postoji")
            ));

        if (!user.isActive()) {
            throw new FieldErrorsException(
                HttpStatus.FORBIDDEN,
                Map.of("form", "Korisnički račun nije aktivan")
            );
        }

        if (!passwordEncoder.matches(
                request.currentPassword(),
                user.getPasswordHash())) {

            throw new FieldErrorsException(
                HttpStatus.BAD_REQUEST,
                Map.of("currentPassword", "Trenutačna lozinka nije ispravna")
            );
        }

        user.setPasswordHash(
            passwordEncoder.encode(request.newPassword())
        );

        userRepository.save(user);
    }
}
