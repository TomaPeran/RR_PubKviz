package com.example.app.quiz;

import com.example.app.auth.AccessInterceptor;
import com.example.app.auth.RequireRole;
import com.example.app.user.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Pitanja kviza – samo Organizator, i to samo za svoje kvizove (provjera u QuestionService). */
@RestController
@RequestMapping("/api/quizzes/{quizId}/questions")
@RequireRole(Role.ORGANIZER)
public class QuestionController {

    private final QuestionService questionService;

    public QuestionController(QuestionService questionService) {
        this.questionService = questionService;
    }

    @GetMapping
    public QuizQuestionsResponse list(@PathVariable Long quizId, HttpServletRequest http) {
        return questionService.list(quizId, AccessInterceptor.currentUser(http));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionResponse add(@PathVariable Long quizId, @Valid @RequestBody QuestionRequest request,
                                HttpServletRequest http) {
        return questionService.add(quizId, request, AccessInterceptor.currentUser(http));
    }

    /** Kopira postojeće pitanje (iz bilo kojeg kviza) na kraj ovog kviza, npr. iz popisa pitanja kategorije. */
    @PostMapping("/copy/{sourceId}")
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionResponse copy(@PathVariable Long quizId, @PathVariable Long sourceId, HttpServletRequest http) {
        return questionService.copy(quizId, sourceId, AccessInterceptor.currentUser(http));
    }

    @PutMapping("/{questionId}")
    public QuestionResponse update(@PathVariable Long quizId, @PathVariable Long questionId,
                                   @Valid @RequestBody QuestionRequest request, HttpServletRequest http) {
        return questionService.update(quizId, questionId, request, AccessInterceptor.currentUser(http));
    }

    @DeleteMapping("/{questionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long quizId, @PathVariable Long questionId, HttpServletRequest http) {
        questionService.delete(quizId, questionId, AccessInterceptor.currentUser(http));
    }
}
