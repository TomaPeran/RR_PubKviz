package com.example.app.score;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.quiz.Question;
import com.example.app.quiz.QuestionRepository;
import com.example.app.quiz.Quiz;
import com.example.app.quiz.QuizRepository;
import com.example.app.team.TeamRegistration;
import com.example.app.team.TeamRegistrationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Unos i pregled bodova timova po pitanju; samo organizator koji je kreirao kviz. */
@Service
public class ScoreService {

    static final String QUIZ_NOT_FOUND = "Kviz ne postoji";
    static final String NOT_YOURS = "Možeš bodovati samo svoje kvizove";
    static final String CANCELLED = "Kviz je otkazan, bodovi se ne mogu unositi";
    static final String CLOSED = "Kviz nije pokrenut u roku i zatvoren je, bodovi se ne mogu unositi";
    static final String FINISHED = "Kviz je završen, bodovi se više ne mogu mijenjati";
    static final String NOT_FINISHED = "Konačni poredak bit će dostupan kad organizator završi kviz";
    static final String NOT_REGISTERED = "Tim nije prijavljen na ovaj kviz";
    static final String NO_SUCH_QUESTION = "Pitanje ne postoji na ovom kvizu";

    private final ScoreRepository scores;
    private final QuizRepository quizzes;
    private final QuestionRepository questions;
    private final TeamRegistrationRepository registrations;

    public ScoreService(ScoreRepository scores, QuizRepository quizzes, QuestionRepository questions,
                        TeamRegistrationRepository registrations) {
        this.scores = scores;
        this.quizzes = quizzes;
        this.questions = questions;
        this.registrations = registrations;
    }

    /** Tablica bodova: pitanja po rednom broju, aktivno prijavljeni timovi po nazivu, s ukupnim zbrojem. */
    @Transactional(readOnly = true)
    public ScoreSheetResponse sheet(Long quizId, CurrentUser organizer) {
        Quiz quiz = ownedQuiz(quizzes.findById(quizId), organizer);
        List<ScoreSheetResponse.QuestionColumn> columns = questions.findByQuizIdOrderByPositionAsc(quizId).stream()
                .map(q -> new ScoreSheetResponse.QuestionColumn(q.getId(), q.getPosition(), q.getText()))
                .toList();
        Map<Long, List<Score>> byRegistration = new HashMap<>();
        for (Score s : scores.findByQuizId(quizId)) {
            byRegistration.computeIfAbsent(s.getRegistration().getId(), id -> new ArrayList<>()).add(s);
        }
        List<ScoreSheetResponse.TeamRow> rows = registrations
                .findByQuizIdAndStatusOrderByTeamNameAsc(quizId, TeamRegistration.ACTIVE).stream()
                .map(r -> row(r, byRegistration.getOrDefault(r.getId(), List.of())))
                .toList();
        return new ScoreSheetResponse(quiz.getId(), quiz.getName(), quiz.getStatus(), columns, rows);
    }

    /**
     * Konačni poredak završenog kviza, za svakog prijavljenog korisnika: timovi po ukupnim bodovima, od najviše.
     * Timovi s jednakim zbrojem dijele mjesto (npr. 1, 1, 3), a među njima su poredani po nazivu.
     */
    @Transactional(readOnly = true)
    public StandingsResponse standings(Long quizId) {
        Quiz quiz = quizzes.findById(quizId).orElseThrow(() -> error(HttpStatus.NOT_FOUND, QUIZ_NOT_FOUND));
        if (!Quiz.FINISHED.equals(quiz.getStatus())) throw error(HttpStatus.CONFLICT, NOT_FINISHED);
        Map<Long, BigDecimal> totals = new HashMap<>();
        for (Score s : scores.findByQuizId(quizId)) {
            totals.merge(s.getRegistration().getId(), s.getPoints(), BigDecimal::add);
        }
        // Već poredano po nazivu tima; stabilno sortiranje po bodovima čuva taj redoslijed kod jednakog zbroja.
        List<TeamRegistration> teams = new ArrayList<>(
                registrations.findByQuizIdAndStatusOrderByTeamNameAsc(quizId, TeamRegistration.ACTIVE));
        teams.sort(Comparator.comparing((TeamRegistration r) -> totals.getOrDefault(r.getId(), BigDecimal.ZERO))
                .reversed());
        List<StandingsResponse.Place> places = new ArrayList<>();
        for (int i = 0; i < teams.size(); i++) {
            BigDecimal total = totals.getOrDefault(teams.get(i).getId(), BigDecimal.ZERO);
            boolean tied = i > 0 && total.compareTo(places.get(i - 1).total()) == 0;
            int rank = tied ? places.get(i - 1).rank() : i + 1;
            places.add(new StandingsResponse.Place(rank, teams.get(i).getTeam().getName(), total));
        }
        return new StandingsResponse(quiz.getId(), quiz.getName(), places);
    }

    /**
     * Upisuje (ili mijenja) bodove tima za pitanje i vraća red tima s novim ukupnim zbrojem.
     * Kviz je zaključan do kraja transakcije, da dva istovremena unosa za isto polje ne stvore dva retka.
     */
    @Transactional
    public ScoreSheetResponse.TeamRow save(Long quizId, ScoreRequest request, CurrentUser organizer) {
        Quiz quiz = ownedQuiz(quizzes.findByIdForUpdate(quizId), organizer);
        if (Quiz.CANCELLED.equals(quiz.getStatus())) throw error(HttpStatus.CONFLICT, CANCELLED);
        if (Quiz.CLOSED.equals(quiz.getStatus())) throw error(HttpStatus.CONFLICT, CLOSED);
        if (Quiz.FINISHED.equals(quiz.getStatus())) throw error(HttpStatus.CONFLICT, FINISHED);
        TeamRegistration registration = registrations
                .findByIdAndQuizIdAndStatus(request.registrationId(), quizId, TeamRegistration.ACTIVE)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, NOT_REGISTERED));
        Question question = questions.findByIdAndQuizId(request.questionId(), quizId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, NO_SUCH_QUESTION));

        scores.findByRegistrationIdAndQuestionId(registration.getId(), question.getId())
                .ifPresentOrElse(s -> s.setPoints(request.points()),
                        () -> scores.save(new Score(registration, question, request.points())));
        scores.flush();
        return row(registration, scores.findByRegistrationId(registration.getId()));
    }

    private static ScoreSheetResponse.TeamRow row(TeamRegistration registration, List<Score> teamScores) {
        Map<Long, BigDecimal> points = new LinkedHashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Score s : teamScores) {
            points.put(s.getQuestion().getId(), s.getPoints());
            total = total.add(s.getPoints());
        }
        return new ScoreSheetResponse.TeamRow(registration.getId(), registration.getTeam().getName(), points, total);
    }

    private static Quiz ownedQuiz(Optional<Quiz> found, CurrentUser organizer) {
        Quiz quiz = found.orElseThrow(() -> error(HttpStatus.NOT_FOUND, QUIZ_NOT_FOUND));
        if (!quiz.getOrganizer().getId().equals(organizer.id())) {
            throw error(HttpStatus.FORBIDDEN, NOT_YOURS);
        }
        return quiz;
    }

    private static FieldErrorsException error(HttpStatus status, String message) {
        return new FieldErrorsException(status, Map.of("form", message));
    }
}
