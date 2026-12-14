package com.example.app.team;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.quiz.AvailableQuizResponse;
import com.example.app.quiz.AvailableQuizService;
import com.example.app.quiz.Quiz;
import com.example.app.quiz.QuizRepository;
import com.example.app.quiz.QuizService;
import com.example.app.score.Ranking;
import com.example.app.score.ScoreService;
import com.example.app.user.Role;
import com.example.app.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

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
    private ScoreService scoreService;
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

        scoreService = mock(ScoreService.class);
        service = new TeamRegistrationService(registrations, teams, quizzes, quizService, availableQuizService,
                scoreService);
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
        verify(registrations, never()).save(any());
        return e;
    }

    @Test
    void leaderRegistersTeamAndGetsUpdatedFreeSpots() {
        AvailableQuizResponse updated = new AvailableQuizResponse(10L, "Kviz", null, quiz.getStartsAt(), "Pub",
                Quiz.OPEN, "Organizator", 8, 1, 7, false);
        when(availableQuizService.details(10L)).thenReturn(updated);

        TeamRegistrationResponse response = service.register(10L, REQUEST, LEADER);

        ArgumentCaptor<TeamRegistration> saved = ArgumentCaptor.forClass(TeamRegistration.class);
        verify(registrations).save(saved.capture());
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
        when(registrations.findByTeamIdAndQuizId(20L, 10L))
                .thenReturn(Optional.of(new TeamRegistration(mock(Team.class), quiz)));

        assertFailure(registerFails(LEADER), HttpStatus.CONFLICT, TeamRegistrationService.ALREADY_REGISTERED);
    }

    @Test
    void concurrentDuplicateIsReportedAsAlreadyRegistered() {
        doThrow(new DataIntegrityViolationException("uq_registration_team_quiz")).when(registrations).flush();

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

    /** Aktivna prijava tima 20 na kviz 10. */
    private TeamRegistration activeRegistration() {
        TeamRegistration registration = new TeamRegistration(mock(Team.class), quiz);
        when(registrations.findByTeamIdAndQuizId(20L, 10L)).thenReturn(Optional.of(registration));
        return registration;
    }

    private FieldErrorsException cancelFails(CurrentUser user) {
        return assertThrows(FieldErrorsException.class, () -> service.cancel(10L, 20L, user));
    }

    @Test
    void leaderCancelsRegistrationAndSpotIsFreed() {
        TeamRegistration registration = activeRegistration();
        AvailableQuizResponse freed = new AvailableQuizResponse(10L, "Kviz", null, quiz.getStartsAt(), "Pub",
                Quiz.OPEN, "Organizator", 8, 0, 8, false);
        when(availableQuizService.details(10L)).thenReturn(freed);

        TeamRegistrationResponse response = service.cancel(10L, 20L, LEADER);

        assertEquals(TeamRegistration.CANCELLED, registration.getStatus());
        verify(registrations).flush();
        assertEquals(8, response.quiz().freeSpots());
        assertEquals("Kvizaši", response.teamName());
    }

    @Test
    void onlyLeaderCanCancelRegistration() {
        TeamRegistration registration = activeRegistration();

        assertFailure(cancelFails(MEMBER), HttpStatus.FORBIDDEN, TeamRegistrationService.NOT_LEADER_CANCEL);
        assertTrue(registration.isActive());
    }

    @Test
    void registrationCannotBeCancelledAfterQuizStarted() {
        quiz = quizStarting(OffsetDateTime.now().minusMinutes(1));
        TeamRegistration registration = activeRegistration();

        assertFailure(cancelFails(LEADER), HttpStatus.CONFLICT, TeamRegistrationService.STARTED_CANCEL);
        assertTrue(registration.isActive());
    }

    @Test
    void registrationOfCancelledQuizCannotBeCancelled() {
        activeRegistration();
        quiz.cancel();

        assertFailure(cancelFails(LEADER), HttpStatus.CONFLICT, TeamRegistrationService.QUIZ_CANCELLED);
    }

    @Test
    void cancellingWithoutActiveRegistrationIsNotFound() {
        TeamRegistration registration = activeRegistration();
        registration.cancel();

        assertFailure(cancelFails(LEADER), HttpStatus.NOT_FOUND, TeamRegistrationService.NOT_REGISTERED);
    }

    @Test
    void cancelledRegistrationIsReactivatedOnNewRegistration() {
        TeamRegistration registration = activeRegistration();
        registration.cancel();

        service.register(10L, REQUEST, LEADER);

        assertTrue(registration.isActive());
        verify(registrations, never()).save(any());
        verify(quizService).requireFreeSpot(quiz);
    }

    private static final CurrentUser ORGANIZER = new CurrentUser(2L, "Organizer Test", "organizer", "org@example.com", Role.ORGANIZER);
    private static final CurrentUser OTHER_ORGANIZER = new CurrentUser(5L, "Drugi", "drugi", "drugi@example.com", Role.ORGANIZER);

    /** Kviz id 11 s maksimalno 8 timova, kreirao ga je ORGANIZER. */
    private void ownedQuiz() {
        User organizer = mock(User.class);
        when(organizer.getId()).thenReturn(2L);
        when(quizzes.findById(11L)).thenReturn(Optional.of(
                new Quiz(organizer, "Pub kviz", null, OffsetDateTime.now().plusDays(1), "Pub", 8)));
    }

    private static TeamRegistration registration(String teamName, String leaderName, int members) {
        User leader = mock(User.class);
        when(leader.getName()).thenReturn(leaderName);
        Team team = mock(Team.class);
        when(team.getName()).thenReturn(teamName);
        when(team.getLeader()).thenReturn(leader);
        when(team.getMembers()).thenReturn(IntStream.range(0, members)
                .mapToObj(i -> mock(User.class)).collect(Collectors.toSet()));
        TeamRegistration r = mock(TeamRegistration.class);
        when(r.getTeam()).thenReturn(team);
        return r;
    }

    @Test
    void organizerSeesRegisteredTeamsWithMemberCountsAndCapacity() {
        ownedQuiz();
        List<TeamRegistration> registered = List.of(
                registration("Kvizaši", "Player One", 3),
                registration("Znalci", "Player Two", 1));
        when(registrations.findByQuizIdAndStatusOrderByRegisteredAtAsc(11L, TeamRegistration.ACTIVE)).thenReturn(registered);

        RegisteredTeamsResponse response = service.registeredTeams(11L, ORGANIZER);

        assertEquals(2, response.registered());
        assertEquals(8, response.maxTeams());
        assertEquals(List.of("Kvizaši", "Znalci"),
                response.teams().stream().map(RegisteredTeamsResponse.RegisteredTeam::teamName).toList());
        assertEquals(List.of(3, 1),
                response.teams().stream().map(RegisteredTeamsResponse.RegisteredTeam::memberCount).toList());
        assertEquals("Player One", response.teams().get(0).leaderName());
    }

    @Test
    void quizWithoutRegistrationsShowsZero() {
        ownedQuiz();

        RegisteredTeamsResponse response = service.registeredTeams(11L, ORGANIZER);

        assertEquals(0, response.registered());
        assertTrue(response.teams().isEmpty());
    }

    @Test
    void otherOrganizerCannotSeeRegisteredTeams() {
        ownedQuiz();

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.registeredTeams(11L, OTHER_ORGANIZER));

        assertFailure(e, HttpStatus.FORBIDDEN, TeamRegistrationService.NOT_YOUR_QUIZ);
        verify(registrations, never()).findByQuizIdAndStatusOrderByRegisteredAtAsc(any(), any());
    }

    @Test
    void registeredTeamsOfUnknownQuizIsNotFound() {
        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.registeredTeams(99L, ORGANIZER));

        assertFailure(e, HttpStatus.NOT_FOUND, TeamRegistrationService.QUIZ_NOT_FOUND);
    }

    @Test
    void resultsListFinishedQuizzesOfUsersTeams() {
        Team team = mock(Team.class);
        when(team.getId()).thenReturn(20L);
        when(team.getName()).thenReturn("Kvizaši");
        Team other = mock(Team.class);
        when(other.getName()).thenReturn("Alfa");
        Quiz finished = new Quiz(mock(User.class), "Pub kviz", null, OffsetDateTime.now().minusDays(1), "Pub", 8);
        finished.start();
        finished.finish();
        TeamRegistration mine = played(50L, team, finished);
        TeamRegistration alsoMine = played(51L, other, finished);
        when(registrations.findFinishedForMember(3L)).thenReturn(List.of(mine, alsoMine));
        Map<Long, Ranking.Ranked<TeamRegistration>> places = Map.of(
                50L, new Ranking.Ranked<>(2, mine, new BigDecimal("7.5")),
                51L, new Ranking.Ranked<>(1, alsoMine, new BigDecimal("9")));
        when(scoreService.placesByRegistration(any())).thenReturn(places);

        List<TeamResultResponse> results = service.myResults(LEADER);

        assertEquals(List.of("Kvizaši", "Alfa"), results.stream().map(TeamResultResponse::teamName).toList());
        assertEquals("Pub kviz", results.get(0).quizName());
        assertEquals(20L, results.get(0).teamId());
        assertEquals(2, results.get(0).rank());
        assertEquals(new BigDecimal("7.5"), results.get(0).total());
        assertEquals(1, results.get(1).rank());
        // Dva korisnikova tima na istom kvizu: poredak kviza računa se jednom.
        verify(scoreService, times(1)).placesByRegistration(any());
    }

    private static TeamRegistration played(Long id, Team team, Quiz quiz) {
        TeamRegistration r = mock(TeamRegistration.class);
        when(r.getId()).thenReturn(id);
        when(r.getTeam()).thenReturn(team);
        when(r.getQuiz()).thenReturn(quiz);
        return r;
    }
}
