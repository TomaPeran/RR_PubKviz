package com.example.app.quiz;

import com.example.app.auth.AccessInterceptor;
import com.example.app.auth.RequireRole;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Prikaz pitanja tijekom kviza – bilo koji prijavljeni korisnik; što smije vidjeti odlučuje QuizPlayService. */
@RestController
@RequireRole
public class QuizPlayController {

    private final QuizPlayService playService;

    public QuizPlayController(QuizPlayService playService) {
        this.playService = playService;
    }

    @GetMapping("/api/quizzes/{quizId}/play")
    public QuizPlayResponse play(@PathVariable Long quizId, HttpServletRequest http) {
        return playService.play(quizId, AccessInterceptor.currentUser(http));
    }
}
