package com.example.app.team;

import com.example.app.auth.AccessInterceptor;
import com.example.app.auth.RequireRole;
import com.example.app.user.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Timovi – samo Sudionik; tko smije mijenjati članove provjerava TeamService. */
@RestController
@RequestMapping("/api/teams")
@RequireRole(Role.PARTICIPANT)
public class TeamController {

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    @GetMapping("/mine")
    public List<TeamResponse> mine(HttpServletRequest http) {
        return teamService.mine(AccessInterceptor.currentUser(http));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TeamResponse create(@Valid @RequestBody CreateTeamRequest request, HttpServletRequest http) {
        return teamService.create(request, AccessInterceptor.currentUser(http));
    }

    @DeleteMapping("/{teamId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long teamId, HttpServletRequest http) {
        teamService.delete(teamId, AccessInterceptor.currentUser(http));
    }

    @PostMapping("/{teamId}/members")
    public TeamResponse addMember(@PathVariable Long teamId, @Valid @RequestBody AddMemberRequest request,
                                  HttpServletRequest http) {
        return teamService.addMember(teamId, request, AccessInterceptor.currentUser(http));
    }

    @DeleteMapping("/{teamId}/members/{userId}")
    public TeamResponse removeMember(@PathVariable Long teamId, @PathVariable Long userId, HttpServletRequest http) {
        return teamService.removeMember(teamId, userId, AccessInterceptor.currentUser(http));
    }
}
