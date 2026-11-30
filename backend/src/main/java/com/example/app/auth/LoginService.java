package com.example.app.auth;

import com.example.app.user.User;
import com.example.app.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class LoginService {

    static final String BAD_CREDENTIALS = "Pogrešan e-mail ili lozinka";
    static final String DEACTIVATED = "Račun je deaktiviran. Obrati se administratoru.";

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    /** Hash koji se provjerava kad e-mail ne postoji, da odgovor traje jednako dugo kao za pogrešnu lozinku. */
    private final String dummyHash;

    public LoginService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    /**
     * Provjerava e-mail i lozinku. Za nepostojeći e-mail i pogrešnu lozinku vraća
     * istu poruku, da se ne otkrije koje je polje pogrešno.
     */
    @Transactional(readOnly = true)
    public CurrentUser login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        Optional<User> found = users.findWithRoleByEmailIgnoreCase(email);

        if (found.isEmpty()) {
            passwordEncoder.matches(request.password(), dummyHash);
            throw badCredentials();
        }
        User user = found.get();
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw badCredentials();
        }
        // Tek uz točnu lozinku kažemo da je račun deaktiviran, pa se ni time ne otkriva postoji li e-mail.
        if (!user.isActive()) {
            throw new FieldErrorsException(HttpStatus.FORBIDDEN, Map.of("form", DEACTIVATED));
        }
        return CurrentUser.from(user);
    }

    /** Korisnik iz sesije; prazno ako u međuvremenu više ne postoji ili je deaktiviran. */
    @Transactional(readOnly = true)
    public Optional<CurrentUser> findActive(Long userId) {
        return users.findWithRoleById(userId)
                .filter(User::isActive)
                .map(CurrentUser::from);
    }

    private static FieldErrorsException badCredentials() {
        return new FieldErrorsException(HttpStatus.UNAUTHORIZED, Map.of("form", BAD_CREDENTIALS));
    }
}
