package com.example.app.team;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.quiz.AvailableQuizResponse;
import com.example.app.quiz.AvailableQuizService;
import com.example.app.quiz.Quiz;
import com.example.app.quiz.QuizRepository;
import com.example.app.quiz.QuizService;
import com.example.app.user.Role;
import com.example.app.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TeamRegistrationServiceTest {

    private static final CurrentUser LEADER = new CurrentUser(3L, "Player One", "player1", "p1@example.com", Role.PARTICIPANT);
    private static final CurrentUser MEMBER = new CurrentUser(4L, "Player Two", "player2", "p2@example.com", Role.PARTICIPANT);
    private static final RegisterTeamRequest REQUEST = new RegisterTeamRequest(20L);

    private TeamRegistrationRepository registrations;
    private TeamRepository teams;
    private QuizRepository quizzes;
    private QuizService quizService;
    private AvailableQuizService availableQuizService;
    private Quiz quiz;
    private TeamRegistrationService service;

    @BeforeEach
    void setUp() {
        registrations = mock(TeamRegistrationRepository.class);
        teams = mock(TeamRepository.class);
        quizzes = mock(QuizRepository.class);
        quizService = mock(QuizService.class);
        availableQuizService = mock(AvailableQuizService.class);

        quiz = quizStarting(OffsetDateTime.now().plusDays(3));
        Team team = mock(Team.class);
        when(team.getId()).thenReturn(20L);
        when(team.getName()).thenReturn("Kvizaši");
        when(team.isLedBy(3L)).thenReturn(true);
        when(teams.findById(20L)).thenReturn(Optional.of(team));

        service = new TeamRegistrationService(registrations, teams, quizzes, quizService, availableQuizService);
    }

    private Quiz quizStarting(OffsetDateTime startsAt) {
        Quiz q = new Quiz(mock(User.class), "Kviz", null, startsAt, "Pub", 8);
        when(quizzes.findByIdForUpdate(10L)).thenReturn(Optional.of(q));
        return q;
    }

    private static void assertFailure(FieldErrorsException e, HttpStatus status, String message) {
        assertEquals(status, e.getStatus());
        assertEquals(Map.of("form", message), e.getErrors());
    }

    private FieldErrorsException registerFails(CurrentUser user) {
        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.register(10L, REQUEST, user));
        verify(registrations, never()).saveAndFlush(any());
        return e;
    }

    @Test
    void leaderRegistersTeamAndGetsUpdatedFreeSpots() {
        AvailableQuizResponse updated = new AvailableQuizResponse(10L, "Kviz", null, quiz.getStartsAt(), "Pub",
                Quiz.OPEN, "Organizator", 8, 1, 7, false);
        when(availableQuizService.details(10L)).thenReturn(updated);

        TeamRegistrationResponse response = service.register(10L, REQUEST, LEADER);

        ArgumentCaptor<TeamRegistration> saved = ArgumentCaptor.forClass(TeamRegistration.class);
        verify(registrations).saveAndFlush(saved.capture());
        assertSame(quiz, saved.getValue().getQuiz());
        assertEquals(20L, saved.getValue().getTeam().getId());
        assertEquals(TeamRegistration.ACTIVE, saved.getValue().getStatus());
        assertEquals("Kvizaši", response.teamName());
        assertEquals(7, response.quiz().freeSpots());
        verify(quizService).requireFreeSpot(quiz);
    }

    @Test
    void onlyLeaderCanRegisterTeam() {
        assertFailure(registerFails(MEMBER), HttpStatus.FORBIDDEN, TeamRegistrationService.NOT_LEADER);
    }

    @Test
    void teamCannotRegisterTwice() {
        when(registrations.existsByTeamIdAndQuizId(20L, 10L)).thenReturn(true);

        assertFailure(registerFails(LEADER), HttpStatus.CONFLICT, TeamRegistrationService.ALREADY_REGISTERED);
    }

    @Test
    void concurrentDuplicateIsReportedAsAlreadyRegistered() {
        when(registrations.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq_registration_team_quiz"));

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.register(10L, REQUEST, LEADER));

        assertFailure(e, HttpStatus.CONFLICT, TeamRegistrationService.ALREADY_REGISTERED);
    }

    @Test
    void fullQuizRejectsRegistration() {
        doThrow(new FieldErrorsException(HttpStatus.CONFLICT, Map.of("form", QuizService.FULL)))
                .when(quizService).requireFreeSpot(quiz);

        assertFailure(registerFails(LEADER), HttpStatus.CONFLICT, QuizService.FULL);
    }

    @Test
    void cancelledQuizRejectsRegistration() {
        quiz.cancel();

        assertFailure(registerFails(LEADER), HttpStatus.CONFLICT, TeamRegistrationService.CANCELLED);
    }

    @Test
    void startedQuizRejectsRegistration() {
        quizStarting(OffsetDateTime.now().minusMinutes(1));

        assertFailure(registerFails(LEADER), HttpStatus.CONFLICT, TeamRegistrationService.STARTED);
    }

    @Test
    void unknownQuizOrTeamIsNotFound() {
        when(quizzes.findByIdForUpdate(99L)).thenReturn(Optional.empty());
        FieldErrorsException noQuiz = assertThrows(FieldErrorsException.class, () -> service.register(99L, REQUEST, LEADER));
        assertFailure(noQuiz, HttpStatus.NOT_FOUND, TeamRegistrationService.QUIZ_NOT_FOUND);

        FieldErrorsException noTeam = assertThrows(FieldErrorsException.class,
                () -> service.register(10L, new RegisterTeamRequest(77L), LEADER));
        assertFailure(noTeam, HttpStatus.NOT_FOUND, TeamService.NOT_FOUND);
    }

    @Test
    void ledTeamsAreMarkedWhenAlreadyRegistered() {
        Team registered = mock(Team.class);
        when(registered.getId()).thenReturn(20L);
        when(registered.getName()).thenReturn("Kvizaši");
        Team free = mock(Team.class);
        when(free.getId()).thenReturn(21L);
        when(free.getName()).thenReturn("Znalci");
        when(teams.findLedBy(3L)).thenReturn(List.of(registered, free));
        when(registrations.findTeamIdsLedByUserForQuiz(10L, 3L)).thenReturn(List.of(20L));

        assertEquals(List.of(
                        new TeamRegistrationResponse.LedTeam(20L, "Kvizaši", true),
                        new TeamRegistrationResponse.LedTeam(21L, "Znalci", false)),
                service.ledTeams(10L, LEADER));
    }
}
