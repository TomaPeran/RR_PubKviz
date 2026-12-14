package com.example.app.team;

import com.example.app.auth.AccessInterceptor;
import com.example.app.auth.RequireRole;
import com.example.app.user.Role;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Rezultati kvizova za sudionika: završeni kvizovi na kojima je sudjelovao njegov tim. */
@RestController
@RequireRole(Role.PARTICIPANT)
public class TeamResultsController {

    private final TeamRegistrationService registrationService;

    public TeamResultsController(TeamRegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @GetMapping("/api/teams/results")
    public List<TeamResultResponse> myResults(HttpServletRequest http) {
        return registrationService.myResults(AccessInterceptor.currentUser(http));
    }
}
