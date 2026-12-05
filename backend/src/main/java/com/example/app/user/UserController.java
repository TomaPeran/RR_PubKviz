
package com.example.app.user;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.app.auth.AuthController;
import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    private Long getUserId(HttpServletRequest http) {
        HttpSession session = http.getSession(false);

        Object id = session == null ? null :
            session.getAttribute(AuthController.SESSION_USER_ID);

        if (!(id instanceof Long userId)) {
            throw new FieldErrorsException(
                HttpStatus.UNAUTHORIZED,
                Map.of("form", "Nisi prijavljen")
            );
        }

        return userId;
    }

    @PutMapping("/me")
    public CurrentUser updateProfile(
        @Valid @RequestBody UpdateProfileRequest request,
        HttpServletRequest http
    ) {
        return userService.updateProfile(getUserId(http), request);
    }

    @PutMapping("/me/password")
    public ResponseEntity<Void> changePassword(
        @Valid @RequestBody ChangePasswordRequest request,
        HttpServletRequest http
    ) {
        userService.changePassword(getUserId(http), request);

        return ResponseEntity.noContent().build();
    }
}
