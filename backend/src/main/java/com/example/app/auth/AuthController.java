package com.example.app.auth;

import com.example.app.user.User;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    /** Što se vraća nakon registracije – nikad lozinka ni njezin hash. */
    public record RegisteredUser(Long id, String name, String username, String email, String role) {
        static RegisteredUser from(User u) {
            return new RegisteredUser(u.getId(), u.getName(), u.getUsername(), u.getEmail(), u.getRole().getName());
        }
    }

    private final RegistrationService registrationService;

    public AuthController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisteredUser register(@Valid @RequestBody RegisterRequest request) {
        return RegisteredUser.from(registrationService.register(request));
    }
}
