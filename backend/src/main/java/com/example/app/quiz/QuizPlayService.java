package com.example.app.quiz;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/** Prikaz pitanja tijekom kviza: organizator vidi točne odgovore, ostali ne. */
@Service
public class QuizPlayService {

    static final String NOT_STARTED = "Pitanja će biti dostupna kad kviz počne";
    static final String CANCELLED = "Kviz je otkazan";
    static final String CLOSED = "Kviz nije pokrenut u roku i zatvoren je";

    private final QuizRepository quizzes;
    private final QuestionRepository questions;

    public QuizPlayService(QuizRepository quizzes, QuestionRepository questions) {
        this.quizzes = quizzes;
        this.questions = questions;
    }

    /**
     * Organizator koji je kreirao kviz vidi pitanja uvijek (i prije početka, za pripremu), s točnim odgovorima.
     * Ostali ih vide tek kad ga organizator pokrene (u tijeku ili završen), bez točnih odgovora; inače 404 / 409.
     */
    @Transactional(readOnly = true)
    public QuizPlayResponse play(Long quizId, CurrentUser user) {
        Quiz quiz = quizzes.findById(quizId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, QuizService.NOT_FOUND));
        boolean organizer = quiz.getOrganizer().getId().equals(user.id());
        if (!organizer) requireStarted(quiz);
        List<QuizPlayResponse.PlayQuestion> list = questions.findByQuizIdOrderByPositionAsc(quizId).stream()
                .map(q -> QuizPlayResponse.PlayQuestion.from(q, organizer))
                .toList();
        return new QuizPlayResponse(quiz.getId(), quiz.getName(), organizer, list);
    }

    private static void requireStarted(Quiz quiz) {
        switch (quiz.getStatus()) {
            case Quiz.IN_PROGRESS, Quiz.FINISHED -> { }
            case Quiz.CANCELLED -> throw error(HttpStatus.CONFLICT, CANCELLED);
            case Quiz.CLOSED -> throw error(HttpStatus.CONFLICT, CLOSED);
            default -> throw error(HttpStatus.CONFLICT, NOT_STARTED);
        }
    }

    private static FieldErrorsException error(HttpStatus status, String message) {
        return new FieldErrorsException(status, Map.of("form", message));
    }
}
