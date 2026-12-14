package com.example.app.team;

import com.example.app.auth.AccessInterceptor;
import com.example.app.auth.RequireRole;
import com.example.app.user.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Prijava tima na kviz – samo Sudionik; da je korisnik voditelj tima provjerava TeamRegistrationService.
 * Popis prijavljenih timova je za Organizatora (uloga na metodi ima prednost pred ulogom na klasi).
 */
@RestController
@RequestMapping("/api/quizzes/{quizId}/registrations")
@RequireRole(Role.PARTICIPANT)
public class TeamRegistrationController {

    private final TeamRegistrationService registrationService;

    public TeamRegistrationController(TeamRegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @GetMapping
    @RequireRole(Role.ORGANIZER)
    public RegisteredTeamsResponse registeredTeams(@PathVariable Long quizId, HttpServletRequest http) {
        return registrationService.registeredTeams(quizId, AccessInterceptor.currentUser(http));
    }

    @GetMapping("/my-teams")
    public List<TeamRegistrationResponse.LedTeam> myTeams(@PathVariable Long quizId, HttpServletRequest http) {
        return registrationService.ledTeams(quizId, AccessInterceptor.currentUser(http));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TeamRegistrationResponse register(@PathVariable Long quizId, @Valid @RequestBody RegisterTeamRequest request,
                                             HttpServletRequest http) {
        return registrationService.register(quizId, request, AccessInterceptor.currentUser(http));
    }

    @DeleteMapping("/{teamId}")
    public TeamRegistrationResponse cancel(@PathVariable Long quizId, @PathVariable Long teamId, HttpServletRequest http) {
        return registrationService.cancel(quizId, teamId, AccessInterceptor.currentUser(http));
    }
}
