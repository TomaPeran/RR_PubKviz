package com.example.app.user;

import com.example.app.auth.RequireRole;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Administratorski pregled svih korisnika sustava. */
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
}
