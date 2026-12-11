package com.example.app.quiz;

import com.example.app.auth.FieldErrorsException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Popis dostupnih kvizova i detalji kviza za sudionike (T-19). */
@Service
public class AvailableQuizService {

    private final QuizRepository quizzes;

    public AvailableQuizService(QuizRepository quizzes) {
        this.quizzes = quizzes;
    }

    /** Samo nadolazeći kvizovi koji su otvoreni za prijave (otkazani i završeni se ne prikazuju), najbliži prvi. */
    @Transactional(readOnly = true)
    public List<AvailableQuizResponse> list() {
        List<Quiz> upcoming = quizzes.findByStatusAndStartsAtAfterOrderByStartsAtAsc(Quiz.OPEN, OffsetDateTime.now());
        Map<Long, Long> registered = registrations(upcoming.stream().map(Quiz::getId).toList());
        return upcoming.stream()
                .map(q -> AvailableQuizResponse.from(q, registered.getOrDefault(q.getId(), 0L)))
                .toList();
    }

    /** Detalji jednog kviza. Otkazani i završeni se također prikazuju, sa svojim statusom. */
    @Transactional(readOnly = true)
    public AvailableQuizResponse details(Long quizId) {
        Quiz quiz = quizzes.findWithOrganizerById(quizId)
                .orElseThrow(() -> new FieldErrorsException(HttpStatus.NOT_FOUND, Map.of("form", QuizService.NOT_FOUND)));
        return AvailableQuizResponse.from(quiz, registrations(List.of(quizId)).getOrDefault(quizId, 0L));
    }

    /** Broj aktivnih prijava po kvizu (kvizovi bez prijava nisu u mapi). */
    private Map<Long, Long> registrations(List<Long> quizIds) {
        Map<Long, Long> counts = new HashMap<>();
        if (quizIds.isEmpty()) return counts; // "in ()" nije ispravan SQL
        for (Object[] row : quizzes.countActiveRegistrations(quizIds)) {
            counts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return counts;
    }
}
