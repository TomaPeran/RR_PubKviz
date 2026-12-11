package com.example.app.quiz;

import com.example.app.auth.RequireRole;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Dostupni kvizovi – za svakog prijavljenog korisnika (sudionici biraju kviz na koji će prijaviti tim). */
@RestController
@RequestMapping("/api/quizzes/available")
@RequireRole
public class AvailableQuizController {

    private final AvailableQuizService availableQuizService;

    public AvailableQuizController(AvailableQuizService availableQuizService) {
        this.availableQuizService = availableQuizService;
    }

    @GetMapping
    public List<AvailableQuizResponse> list() {
        return availableQuizService.list();
    }

    @GetMapping("/{id}")
    public AvailableQuizResponse details(@PathVariable Long id) {
        return availableQuizService.details(id);
    }
}
