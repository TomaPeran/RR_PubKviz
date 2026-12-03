package com.example.app.panel;

import com.example.app.auth.AccessInterceptor;
import com.example.app.auth.CurrentUser;
import com.example.app.auth.RequireRole;
import com.example.app.user.Role;
import com.example.app.user.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Početni podaci za stranice organizatora i administracije. Prvi stvarni korisnici
 * {@link RequireRole}; pravi sadržaj (kvizovi, korisnici) dolazi u Sprintu 2 i 4.
 */
@RestController
public class PanelController {

    private final UserRepository users;

    public PanelController(UserRepository users) {
        this.users = users;
    }

    @GetMapping("/api/organizer/panel")
    @RequireRole(Role.ORGANIZER)
    public Map<String, Object> organizerPanel(HttpServletRequest request) {
        CurrentUser me = AccessInterceptor.currentUser(request);
        return Map.of("organizer", me.name());
    }

    @GetMapping("/api/admin/panel")
    @RequireRole(Role.ADMINISTRATOR)
    public Map<String, Object> adminPanel() {
        Map<String, Long> usersByRole = new LinkedHashMap<>();
        for (String role : new String[]{Role.ADMINISTRATOR, Role.ORGANIZER, Role.PARTICIPANT}) {
            usersByRole.put(role, users.countByRole_Name(role));
        }
        return Map.of("usersByRole", usersByRole);
    }
}
