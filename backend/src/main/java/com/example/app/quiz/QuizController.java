package com.example.app.quiz;

import com.example.app.auth.AccessInterceptor;
import com.example.app.auth.RequireRole;
import com.example.app.user.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/quizzes")
public class QuizController {

    private final QuizService quizService;

    public QuizController(QuizService quizService) {
        this.quizService = quizService;
    }

    /** Kreiranje kviza – samo Organizator (ostali dobiju 401/403 od AccessInterceptora). */
    @PostMapping
    @RequireRole(Role.ORGANIZER)
    @ResponseStatus(HttpStatus.CREATED)
    public QuizResponse create(@Valid @RequestBody CreateQuizRequest request, HttpServletRequest http) {
        return quizService.create(request, AccessInterceptor.currentUser(http));
    }

    /** Kvizovi prijavljenog organizatora (stranica "Moji kvizovi"). */
    @GetMapping("/mine")
    @RequireRole(Role.ORGANIZER)
    public List<QuizResponse> mine(HttpServletRequest http) {
        return quizService.mine(AccessInterceptor.currentUser(http));
    }

    /** Jedan kviz, za formu za uređivanje – samo organizator koji ga je kreirao. */
    @GetMapping("/{id}")
    @RequireRole(Role.ORGANIZER)
    public QuizResponse get(@PathVariable Long id, HttpServletRequest http) {
        return quizService.get(id, AccessInterceptor.currentUser(http));
    }

    /** Uređivanje kviza – samo organizator koji ga je kreirao, i ne za završen ili otkazan kviz. */
    @PutMapping("/{id}")
    @RequireRole(Role.ORGANIZER)
    public QuizResponse update(@PathVariable Long id, @Valid @RequestBody CreateQuizRequest request,
                               HttpServletRequest http) {
        return quizService.update(id, request, AccessInterceptor.currentUser(http));
    }

    /** Otkazivanje kviza – samo organizator koji ga je kreirao, dok je kviz otvoren za prijave. */
    @PostMapping("/{id}/cancel")
    @RequireRole(Role.ORGANIZER)
    public QuizResponse cancel(@PathVariable Long id, HttpServletRequest http) {
        return quizService.cancel(id, AccessInterceptor.currentUser(http));
    }

    /** Pokretanje kviza – samo organizator koji ga je kreirao; uvjete provjerava QuizService. */
    @PostMapping("/{id}/start")
    @RequireRole(Role.ORGANIZER)
    public QuizResponse start(@PathVariable Long id, HttpServletRequest http) {
        return quizService.start(id, AccessInterceptor.currentUser(http));
    }

    /** Završetak kviza – samo organizator koji ga je kreirao, dok je kviz u tijeku. */
    @PostMapping("/{id}/finish")
    @RequireRole(Role.ORGANIZER)
    public QuizResponse finish(@PathVariable Long id, HttpServletRequest http) {
        return quizService.finish(id, AccessInterceptor.currentUser(http));
    }
}
