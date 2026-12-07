package com.example.app.quiz;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@Service
public class QuizService {

    static final String NOT_FOUND = "Kviz ne postoji";
    static final String NOT_YOURS = "Možeš otkazati samo svoje kvizove";
    static final String ALREADY_CANCELLED = "Kviz je već otkazan";
    static final String NOT_CANCELLABLE = "Kviz se više ne može otkazati";

    private final QuizRepository quizzes;
    private final UserRepository users;

    public QuizService(QuizRepository quizzes, UserRepository users) {
        this.quizzes = quizzes;
        this.users = users;
    }

    /** Sprema novi kviz povezan s prijavljenim organizatorom, sa statusom "Otvoren za prijave". */
    @Transactional
    public QuizResponse create(CreateQuizRequest request, CurrentUser organizer) {
        String description = request.description() == null || request.description().isBlank()
                ? null
                : request.description().trim();

        Quiz quiz = new Quiz(
                users.getReferenceById(organizer.id()),
                request.name().trim(),
                description,
                request.startsAt(),
                request.location().trim(),
                request.maxTeams());
        return QuizResponse.from(quizzes.save(quiz));
    }

    /** Kvizovi koje je kreirao ovaj organizator. */
    @Transactional(readOnly = true)
    public List<QuizResponse> mine(CurrentUser organizer) {
        return quizzes.findByOrganizerIdOrderByStartsAtAsc(organizer.id()).stream()
                .map(QuizResponse::from)
                .toList();
    }

    /**
     * Otkazuje kviz. Smije ga otkazati samo organizator koji ga je kreirao, i to dok je
     * još otvoren za prijave (status "open"); inače 404 / 403 / 409 s porukom za frontend.
     */
    @Transactional
    public QuizResponse cancel(Long quizId, CurrentUser organizer) {
        Quiz quiz = quizzes.findById(quizId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, NOT_FOUND));
        if (!quiz.getOrganizer().getId().equals(organizer.id())) {
            throw error(HttpStatus.FORBIDDEN, NOT_YOURS);
        }
        if (Quiz.CANCELLED.equals(quiz.getStatus())) {
            throw error(HttpStatus.CONFLICT, ALREADY_CANCELLED);
        }
        // Kviz kojem je vrijeme početka prošlo više se ne može otkazati, čak i ako ga zakazani posao
        // (finishStartedQuizzes) još nije označio kao završenog.
        if (!Quiz.OPEN.equals(quiz.getStatus()) || !quiz.getStartsAt().isAfter(OffsetDateTime.now())) {
            throw error(HttpStatus.CONFLICT, NOT_CANCELLABLE);
        }
        quiz.cancel(); // sprema se pri kraju transakcije
        return QuizResponse.from(quiz);
    }

    private static FieldErrorsException error(HttpStatus status, String message) {
        return new FieldErrorsException(status, Map.of("form", message));
    }

    /**
     * Kad vrijeme početka kviza prođe, prijave se zatvaraju i kviz prelazi iz "open" u "finished".
     * Poziva ga {@link QuizStatusScheduler} svake minute. Vraća broj promijenjenih kvizova.
     */
    @Transactional
    public int finishStartedQuizzes() {
        return quizzes.finishStarted(OffsetDateTime.now());
    }
}
