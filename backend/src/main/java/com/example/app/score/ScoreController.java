package com.example.app.score;

import com.example.app.auth.AccessInterceptor;
import com.example.app.auth.RequireRole;
import com.example.app.user.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** Bodovi timova – samo Organizator; da je kviz njegov provjerava ScoreService. Konačni poredak vide svi prijavljeni. */
@RestController
@RequestMapping("/api/quizzes/{quizId}/scores")
@RequireRole(Role.ORGANIZER)
public class ScoreController {

    private final ScoreService scoreService;

    public ScoreController(ScoreService scoreService) {
        this.scoreService = scoreService;
    }

    @GetMapping
    public ScoreSheetResponse sheet(@PathVariable Long quizId, HttpServletRequest http) {
        return scoreService.sheet(quizId, AccessInterceptor.currentUser(http));
    }

    @PutMapping
    public ScoreSheetResponse.TeamRow save(@PathVariable Long quizId, @Valid @RequestBody ScoreRequest request,
                                           HttpServletRequest http) {
        return scoreService.save(quizId, request, AccessInterceptor.currentUser(http));
    }

    /** Konačni poredak – bilo koji prijavljeni korisnik (uloga na metodi ima prednost pred ulogom na klasi). */
    @GetMapping("/standings")
    @RequireRole
    public StandingsResponse standings(@PathVariable Long quizId) {
        return scoreService.standings(quizId);
    }
}
