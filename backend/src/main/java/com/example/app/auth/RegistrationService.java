package com.example.app.auth;

import com.example.app.user.Role;
import com.example.app.user.RoleRepository;
import com.example.app.user.User;
import com.example.app.user.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@Service
public class RegistrationService {

    static final String EMAIL_TAKEN = "E-mail je već registriran";
    static final String USERNAME_TAKEN = "Korisničko ime je zauzeto";
    static final String PASSWORDS_DIFFER = "Lozinke se ne podudaraju";

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;

    public RegistrationService(UserRepository users, RoleRepository roles, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
    }

    /** Sprema novog korisnika s ulogom Participant i hashiranom lozinkom. */
    @Transactional
    public User register(RegisterRequest request) {
        if (!request.password().equals(request.confirmPassword())) {
            throw new FieldErrorsException(HttpStatus.BAD_REQUEST,
                    Map.of("confirmPassword", PASSWORDS_DIFFER));
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String username = request.username().trim();

        Map<String, String> taken = new LinkedHashMap<>();
        if (users.existsByEmailIgnoreCase(email)) taken.put("email", EMAIL_TAKEN);
        if (users.existsByUsernameIgnoreCase(username)) taken.put("username", USERNAME_TAKEN);
        if (!taken.isEmpty()) throw new FieldErrorsException(HttpStatus.CONFLICT, taken);

        Role participant = roles.findByName(Role.PARTICIPANT)
                .orElseThrow(() -> new IllegalStateException("Uloga Participant ne postoji u bazi"));

        User user = new User(request.name().trim(), username, email,
                passwordEncoder.encode(request.password()), participant);
        try {
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Dvije istovremene registracije s istim podacima: provjera gore je prošla, ali baza je odbila drugu.
            throw new FieldErrorsException(HttpStatus.CONFLICT,
                    Map.of("email", "E-mail ili korisničko ime je u međuvremenu zauzeto"));
        }
    }
}
