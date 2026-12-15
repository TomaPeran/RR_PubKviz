package com.example.app.quiz;

import com.example.app.auth.FieldErrorsException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Administratorski pregled svih kvizova u sustavu, s filtrom po statusu. */
@Service
public class AdminQuizService {

    static final String UNKNOWN_STATUS = "Nepoznat status kviza";
    private static final Set<String> STATUSES =
            Set.of(Quiz.OPEN, Quiz.IN_PROGRESS, Quiz.FINISHED, Quiz.CANCELLED, Quiz.CLOSED);

    private final QuizRepository quizzes;

    public AdminQuizService(QuizRepository quizzes) {
        this.quizzes = quizzes;
    }

    /** Svi kvizovi, ili samo oni u danom statusu; najnoviji prvi. Prazan status znači bez filtra. */
    @Transactional(readOnly = true)
    public List<AdminQuizResponse> all(String status) {
        if (status == null || status.isBlank()) {
            return quizzes.findAllByOrderByStartsAtDescIdDesc().stream().map(AdminQuizResponse::from).toList();
        }
        if (!STATUSES.contains(status)) {
            throw new FieldErrorsException(HttpStatus.BAD_REQUEST, Map.of("status", UNKNOWN_STATUS));
        }
        return quizzes.findByStatusOrderByStartsAtDescIdDesc(status).stream().map(AdminQuizResponse::from).toList();
    }
}
