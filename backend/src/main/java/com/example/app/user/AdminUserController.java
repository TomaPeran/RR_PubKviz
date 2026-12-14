package com.example.app.user;

import com.example.app.auth.AccessInterceptor;
import com.example.app.auth.RequireRole;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Administratorski pregled svih korisnika sustava te deaktivacija i ponovna aktivacija računa. */
@RestController
@RequireRole(Role.ADMINISTRATOR)
public class AdminUserController {

    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/api/admin/users")
    public List<UserSummaryResponse> allUsers() {
        return userService.allUsers();
    }

    @PostMapping("/api/admin/users/{id}/deactivate")
    public UserSummaryResponse deactivate(@PathVariable Long id, HttpServletRequest http) {
        return userService.setActive(id, false, AccessInterceptor.currentUser(http));
    }

    @PostMapping("/api/admin/users/{id}/activate")
    public UserSummaryResponse activate(@PathVariable Long id, HttpServletRequest http) {
        return userService.setActive(id, true, AccessInterceptor.currentUser(http));
    }
}
