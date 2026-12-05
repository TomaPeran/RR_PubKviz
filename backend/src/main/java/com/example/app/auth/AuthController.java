package com.example.app.auth;

import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.app.user.User;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    /** Ključ pod kojim se u sesiji pamti ID prijavljenog korisnika. */
    public static final String SESSION_USER_ID = "userId";

    /** Što se vraća nakon registracije – nikad lozinka ni njezin hash. */
    public record RegisteredUser(Long id, String name, String username, String email, String role) {
        static RegisteredUser from(User u) {
            return new RegisteredUser(u.getId(), u.getName(), u.getUsername(), u.getEmail(), u.getRole().getName());
        }
    }

    private final RegistrationService registrationService;
    private final LoginService loginService;

    public AuthController(RegistrationService registrationService, LoginService loginService) {
        this.registrationService = registrationService;
        this.loginService = loginService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisteredUser register(@Valid @RequestBody RegisterRequest request) {
        return RegisteredUser.from(registrationService.register(request));
    }

    /**
     * Prijava: nakon uspjeha korisnik se pamti u sesiji na serveru, a preglednik
     * dobiva kolačić JSESSIONID (HttpOnly) koji šalje uz svaki sljedeći zahtjev.
     */
    @PostMapping("/login")
    public CurrentUser login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        CurrentUser user = loginService.login(request);
        HttpSession session = http.getSession(true);
        http.changeSessionId(); // novi ID sesije nakon prijave (zaštita od "session fixation")
        session.setAttribute(SESSION_USER_ID, user.id());
        return user;
    }

    /** Tko je prijavljen – frontend ovo poziva pri svakom učitavanju stranice. */
    @GetMapping("/me")
    public CurrentUser me(HttpServletRequest http) {
        HttpSession session = http.getSession(false);
        Object userId = session == null ? null : session.getAttribute(SESSION_USER_ID);
        if (!(userId instanceof Long id)) {
            throw notLoggedIn();
        }
        return loginService.findActive(id).orElseThrow(() -> {
            session.invalidate(); // korisnik obrisan ili deaktiviran dok je bio prijavljen
            return notLoggedIn();
        });
    }
    
    private static FieldErrorsException notLoggedIn() {
        return new FieldErrorsException(HttpStatus.UNAUTHORIZED, Map.of("form", "Nisi prijavljen"));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(
            HttpServletRequest http,
            HttpServletResponse response) {

        HttpSession session = http.getSession(false);

        if (session != null) {
            session.invalidate();
        }

        ResponseCookie cookie = ResponseCookie
                .from("JSESSIONID", "")
                .httpOnly(true)
                .secure(false) // true u produkciji ako koristiš HTTPS
                .path("/")
                .maxAge(0)
                .sameSite("Lax")
                .build();

        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
