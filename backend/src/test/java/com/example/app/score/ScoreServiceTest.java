package com.example.app.score;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.quiz.Question;
import com.example.app.quiz.QuestionRepository;
import com.example.app.quiz.Quiz;
import com.example.app.quiz.QuizRepository;
import com.example.app.team.Team;
import com.example.app.team.TeamRegistration;
import com.example.app.team.TeamRegistrationRepository;
import com.example.app.user.Role;
import com.example.app.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ScoreServiceTest {

    private static final CurrentUser ORGANIZER = new CurrentUser(2L, "Organizer Test", "organizer", "org@example.com", Role.ORGANIZER);
    private static final CurrentUser OTHER = new CurrentUser(5L, "Drugi", "drugi", "drugi@example.com", Role.ORGANIZER);

    private ScoreRepository scores;
    private QuizRepository quizzes;
    private QuestionRepository questions;
    private TeamRegistrationRepository registrations;
    private Quiz quiz;
    private TeamRegistration registration;
    private Question q1;
    private Question q2;
    private ScoreService service;

    private static TeamRegistration registration(long id, String teamName) {
        Team team = mock(Team.class);
        when(team.getName()).thenReturn(teamName);
        TeamRegistration r = mock(TeamRegistration.class);
        when(r.getId()).thenReturn(id);
        when(r.getTeam()).thenReturn(team);
        return r;
    }

    private static Question question(long id, long position) {
        Question q = mock(Question.class);
        when(q.getId()).thenReturn(id);
        when(q.getPosition()).thenReturn(position);
        when(q.getText()).thenReturn("Pitanje " + position);
        return q;
    }

    @BeforeEach
    void setUp() {
        scores = mock(ScoreRepository.class);
        quizzes = mock(QuizRepository.class);
        questions = mock(QuestionRepository.class);
        registrations = mock(TeamRegistrationRepository.class);

        User organizerEntity = mock(User.class);
        when(organizerEntity.getId()).thenReturn(2L);
        quiz = new Quiz(organizerEntity, "Kviz", null, OffsetDateTime.now().minusHours(1), "Pub", 8);
        when(quizzes.findById(10L)).thenReturn(Optional.of(quiz));
        when(quizzes.findByIdForUpdate(10L)).thenReturn(Optional.of(quiz));

        registration = registration(30L, "Kvizaši");
        q1 = question(5L, 1);
        q2 = question(6L, 2);
        when(registrations.findByIdAndQuizIdAndStatus(30L, 10L, TeamRegistration.ACTIVE)).thenReturn(Optional.of(registration));
        when(questions.findByIdAndQuizId(5L, 10L)).thenReturn(Optional.of(q1));

        service = new ScoreService(scores, quizzes, questions, registrations);
    }

    private static ScoreRequest request(String points) {
        return new ScoreRequest(30L, 5L, new BigDecimal(points));
    }

    private static void assertFailure(FieldErrorsException e, HttpStatus status, String message) {
        assertEquals(status, e.getStatus());
        assertEquals(Map.of("form", message), e.getErrors());
    }

    private FieldErrorsException saveFails(ScoreRequest request, CurrentUser user) {
        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.save(10L, request, user));
        verify(scores, never()).save(any());
        return e;
    }

    /** Na kviz je prijavljen samo tim "Kvizaši" (prijava 30) s danim bodovima. */
    private void onlyTeamHas(Score... teamScores) {
        when(registrations.findByQuizIdAndStatusOrderByTeamNameAsc(10L, TeamRegistration.ACTIVE))
                .thenReturn(List.of(registration));
        when(scores.findByQuizId(10L)).thenReturn(List.of(teamScores));
    }

    @Test
    void newScoreIsStoredAndTotalIncludesIt() {
        when(scores.findByRegistrationIdAndQuestionId(30L, 5L)).thenReturn(Optional.empty());
        onlyTeamHas(new Score(registration, q1, new BigDecimal("2")), new Score(registration, q2, new BigDecimal("1.5")));

        ScoreSheetResponse.TeamRow row = service.save(10L, request("2"), ORGANIZER).teams().get(0);

        ArgumentCaptor<Score> saved = ArgumentCaptor.forClass(Score.class);
        verify(scores).save(saved.capture());
        assertSame(registration, saved.getValue().getRegistration());
        assertSame(q1, saved.getValue().getQuestion());
        assertEquals(new BigDecimal("2"), saved.getValue().getPoints());
        assertEquals(0, new BigDecimal("3.5").compareTo(row.total()));
        assertEquals(Map.of(5L, new BigDecimal("2"), 6L, new BigDecimal("1.5")), row.points());
        assertEquals("Kvizaši", row.teamName());
    }

    @Test
    void existingScoreIsOverwritten() {
        Score existing = new Score(registration, q1, new BigDecimal("1"));
        when(scores.findByRegistrationIdAndQuestionId(30L, 5L)).thenReturn(Optional.of(existing));
        onlyTeamHas(existing);

        ScoreSheetResponse.TeamRow row = service.save(10L, request("0"), ORGANIZER).teams().get(0);

        assertEquals(new BigDecimal("0"), existing.getPoints());
        verify(scores, never()).save(any());
        assertEquals(0, BigDecimal.ZERO.compareTo(row.total()));
    }

    @Test
    void onlyQuizOwnerCanEnterScores() {
        assertFailure(saveFails(request("1"), OTHER), HttpStatus.FORBIDDEN, ScoreService.NOT_YOURS);
    }

    @Test
    void cancelledQuizCannotBeScored() {
        quiz.cancel();

        assertFailure(saveFails(request("1"), ORGANIZER), HttpStatus.CONFLICT, ScoreService.CANCELLED);
    }

    @Test
    void teamMustBeRegisteredOnThisQuiz() {
        ScoreRequest otherTeam = new ScoreRequest(99L, 5L, BigDecimal.ONE);

        assertFailure(saveFails(otherTeam, ORGANIZER), HttpStatus.NOT_FOUND, ScoreService.NOT_REGISTERED);
    }

    @Test
    void questionMustBelongToThisQuiz() {
        ScoreRequest otherQuestion = new ScoreRequest(30L, 77L, BigDecimal.ONE);

        assertFailure(saveFails(otherQuestion, ORGANIZER), HttpStatus.NOT_FOUND, ScoreService.NO_SUCH_QUESTION);
    }

    @Test
    void unknownQuizIsNotFound() {
        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.sheet(99L, ORGANIZER));

        assertFailure(e, HttpStatus.NOT_FOUND, ScoreService.QUIZ_NOT_FOUND);
    }

    @Test
    void sheetListsQuestionsAndTeamsWithTotals() {
        TeamRegistration noScores = registration(31L, "Znalci");
        when(questions.findByQuizIdOrderByPositionAsc(10L)).thenReturn(List.of(q1, q2));
        when(registrations.findByQuizIdAndStatusOrderByTeamNameAsc(10L, TeamRegistration.ACTIVE))
                .thenReturn(List.of(registration, noScores));
        when(scores.findByQuizId(10L)).thenReturn(List.of(
                new Score(registration, q1, new BigDecimal("1")),
                new Score(registration, q2, new BigDecimal("0.5"))));

        ScoreSheetResponse sheet = service.sheet(10L, ORGANIZER);

        assertEquals(List.of(5L, 6L), sheet.questions().stream().map(ScoreSheetResponse.QuestionColumn::id).toList());
        assertEquals(List.of("Kvizaši", "Znalci"), sheet.teams().stream().map(ScoreSheetResponse.TeamRow::teamName).toList());
        assertEquals(0, new BigDecimal("1.5").compareTo(sheet.teams().get(0).total()));
        assertEquals(0, BigDecimal.ZERO.compareTo(sheet.teams().get(1).total()));
        assertTrue(sheet.teams().get(1).points().isEmpty());
        assertEquals(List.of(1, 2), sheet.teams().stream().map(ScoreSheetResponse.TeamRow::rank).toList());
    }

    @Test
    void savingScoreReranksOtherTeamsButKeepsRowsByName() {
        TeamRegistration leader = registration(31L, "Alfa");
        when(registrations.findByQuizIdAndStatusOrderByTeamNameAsc(10L, TeamRegistration.ACTIVE))
                .thenReturn(List.of(leader, registration));
        when(scores.findByRegistrationIdAndQuestionId(30L, 5L)).thenReturn(Optional.empty());
        // Nakon spremanja Kvizaši (5) prestižu Alfu (3).
        when(scores.findByQuizId(10L)).thenReturn(List.of(
                new Score(leader, q1, new BigDecimal("3")),
                new Score(registration, q1, new BigDecimal("5"))));

        ScoreSheetResponse sheet = service.save(10L, request("5"), ORGANIZER);

        assertEquals(List.of("Alfa", "Kvizaši"), sheet.teams().stream().map(ScoreSheetResponse.TeamRow::teamName).toList());
        assertEquals(List.of(2, 1), sheet.teams().stream().map(ScoreSheetResponse.TeamRow::rank).toList());
    }

    @Test
    void otherOrganizerCannotSeeSheet() {
        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.sheet(10L, OTHER));

        assertFailure(e, HttpStatus.FORBIDDEN, ScoreService.NOT_YOURS);
    }

    // ---- završen kviz ----

    private void finishQuiz() {
        quiz.start();
        quiz.finish();
    }

    @Test
    void scoresCannotChangeAfterQuizIsFinished() {
        finishQuiz();

        assertFailure(saveFails(request("3"), ORGANIZER), HttpStatus.CONFLICT, ScoreService.FINISHED);
    }

    @Test
    void standingsRankTeamsByTotalAndShareRanksOnTies() {
        finishQuiz();
        TeamRegistration alfa = registration(31L, "Alfa");
        TeamRegistration beta = registration(32L, "Beta");
        TeamRegistration gama = registration(33L, "Gama");
        TeamRegistration delta = registration(34L, "Delta");
        // Repozitorij vraća timove po nazivu.
        when(registrations.findByQuizIdAndStatusOrderByTeamNameAsc(10L, TeamRegistration.ACTIVE))
                .thenReturn(List.of(alfa, beta, delta, gama));
        when(scores.findByQuizId(10L)).thenReturn(List.of(
                new Score(alfa, q1, new BigDecimal("2")),
                new Score(beta, q1, new BigDecimal("3")),
                new Score(beta, q2, new BigDecimal("1.5")),
                new Score(gama, q1, new BigDecimal("4.50"))));

        StandingsResponse standings = service.standings(10L);

        assertEquals(List.of("Beta", "Gama", "Alfa", "Delta"),
                standings.places().stream().map(StandingsResponse.Place::teamName).toList());
        assertEquals(List.of(1, 1, 3, 4),
                standings.places().stream().map(StandingsResponse.Place::rank).toList());
        assertEquals(0, BigDecimal.ZERO.compareTo(standings.places().get(3).total()), "tim bez bodova ima 0");
    }

    @Test
    void placesByRegistrationGiveRankAndTotalOfEachTeam() {
        TeamRegistration alfa = registration(31L, "Alfa");
        TeamRegistration beta = registration(32L, "Beta");
        when(registrations.findByQuizIdAndStatusOrderByTeamNameAsc(10L, TeamRegistration.ACTIVE))
                .thenReturn(List.of(alfa, beta));
        when(scores.findByQuizId(10L)).thenReturn(List.of(
                new Score(alfa, q1, new BigDecimal("2")),
                new Score(beta, q1, new BigDecimal("3"))));

        Map<Long, Ranking.Ranked<TeamRegistration>> places = service.placesByRegistration(10L);

        assertEquals(2, places.get(31L).rank());
        assertEquals(0, new BigDecimal("2").compareTo(places.get(31L).total()));
        assertEquals(1, places.get(32L).rank());
    }

    @Test
    void standingsAreAvailableOnlyForFinishedQuiz() {
        quiz.start();

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.standings(10L));

        assertFailure(e, HttpStatus.CONFLICT, ScoreService.NOT_FINISHED);
    }
}
