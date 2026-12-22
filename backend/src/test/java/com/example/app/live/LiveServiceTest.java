package com.example.app.live;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.category.Category;
import com.example.app.live.LiveDtos.*;
import com.example.app.quiz.AnswerOption;
import com.example.app.quiz.Question;
import com.example.app.quiz.QuestionRepository;
import com.example.app.quiz.Quiz;
import com.example.app.quiz.QuizRepository;
import com.example.app.quiz.QuizService;
import com.example.app.score.ScoreService;
import com.example.app.team.Team;
import com.example.app.team.TeamRegistration;
import com.example.app.team.TeamRegistrationRepository;
import com.example.app.team.TeamRepository;
import com.example.app.user.Role;
import com.example.app.user.RoleRepository;
import com.example.app.user.User;
import com.example.app.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Igranje s mobitela: QR kod, pridruživanje bez registracije, odgovori i automatski bodovi. */
class LiveServiceTest {

    private static final CurrentUser ORGANIZER = new CurrentUser(2L, "Org", "org", "org@example.com", Role.ORGANIZER);
    private static final CurrentUser OTHER_ORG = new CurrentUser(5L, "Drugi", "drugi", "d@example.com", Role.ORGANIZER);
    private static final CurrentUser LEADER = new CurrentUser(40L, "Kvizaši", "gost-1", "g@x", Role.PARTICIPANT);
    private static final CurrentUser STRANGER = new CurrentUser(41L, "Netko", "netko", "n@x", Role.PARTICIPANT);

    private QuizRepository quizzes;
    private QuestionRepository questions;
    private TeamRepository teams;
    private TeamRegistrationRepository registrations;
    private TeamAnswerRepository answers;
    private UserRepository users;
    private QuizService quizService;
    private ScoreService scoreService;
    private LiveService service;
    private Quiz quiz;
    private TeamRegistration registration;
    private Question choiceQ;
    private Question textQ;

    @BeforeEach
    void setUp() {
        quizzes = mock(QuizRepository.class);
        questions = mock(QuestionRepository.class);
        teams = mock(TeamRepository.class);
        registrations = mock(TeamRegistrationRepository.class);
        answers = mock(TeamAnswerRepository.class);
        users = mock(UserRepository.class);
        RoleRepository roles = mock(RoleRepository.class);
        when(roles.findByName(Role.PARTICIPANT)).thenReturn(Optional.of(mock(Role.class)));
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.encode(any())).thenReturn("hash");
        quizService = mock(QuizService.class);
        scoreService = mock(ScoreService.class);

        User organizer = mock(User.class);
        when(organizer.getId()).thenReturn(2L);
        quiz = new Quiz(organizer, "Kviz", null, OffsetDateTime.now().plusMinutes(10), "Faks", 8);
        quiz.assignJoinCode("ABC234");
        when(quizzes.findById(10L)).thenReturn(Optional.of(quiz));
        when(quizzes.findByIdForUpdate(10L)).thenReturn(Optional.of(quiz));
        when(quizzes.findByJoinCode("ABC234")).thenReturn(Optional.of(quiz));
        setId(quiz, 10L);

        Team team = mock(Team.class);
        when(team.getName()).thenReturn("Kvizaši");
        registration = mock(TeamRegistration.class);
        when(registration.getId()).thenReturn(30L);
        when(registration.getTeam()).thenReturn(team);
        when(registration.isActive()).thenReturn(true);
        when(registrations.findTeamIdsLedByUserForQuiz(10L, 40L)).thenReturn(List.of(7L));
        when(registrations.findByTeamIdAndQuizId(7L, 10L)).thenReturn(Optional.of(registration));

        choiceQ = question(5L, 1L, false);
        List<AnswerOption> options = List.of(option("Zagreb", false), option("Split", true),
                option("Rijeka", false), option("Osijek", false));
        when(choiceQ.getOptions()).thenReturn(options);
        textQ = question(6L, 2L, true);
        when(textQ.getTextAnswer()).thenReturn("jedanaest");
        when(textQ.isCorrectText("Jedanaest")).thenReturn(true);

        service = new LiveService(quizzes, questions, teams, registrations, answers, users, roles, encoder,
                quizService, scoreService);
    }

    private Question question(long id, long position, boolean text) {
        Question q = mock(Question.class);
        when(q.getId()).thenReturn(id);
        when(q.getPosition()).thenReturn(position);
        when(q.getText()).thenReturn("Pitanje " + position);
        when(q.isText()).thenReturn(text);
        when(q.getType()).thenReturn(text ? Question.TEXT : Question.CHOICE);
        when(q.getPoints()).thenReturn(2L);
        Category category = mock(Category.class);
        when(category.getName()).thenReturn("Opće");
        when(q.getCategory()).thenReturn(category);
        when(questions.findByIdAndQuizId(id, 10L)).thenReturn(Optional.of(q));
        when(questions.findByQuizIdAndPosition(10L, position)).thenReturn(Optional.of(q));
        return q;
    }

    private static AnswerOption option(String text, boolean correct) {
        AnswerOption o = mock(AnswerOption.class);
        when(o.getText()).thenReturn(text);
        when(o.isCorrect()).thenReturn(correct);
        return o;
    }

    private static void setId(Quiz quiz, long id) {
        try {
            var f = Quiz.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(quiz, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void running(long position, boolean revealed) {
        quiz.start();
        quiz.showQuestion(position, revealed);
    }

    private static void assertError(Runnable call, HttpStatus status, String field, String message) {
        FieldErrorsException e = assertThrows(FieldErrorsException.class, call::run);
        assertEquals(status, e.getStatus());
        assertEquals(Map.of(field, message), e.getErrors());
    }

    // ---------------------------------------------------------------- QR kod

    @Test
    void joinCodeIsCreatedOnceAndStaysTheSame() {
        User organizer = mock(User.class);
        when(organizer.getId()).thenReturn(2L);
        Quiz fresh = new Quiz(organizer, "Novi", null, OffsetDateTime.now().plusDays(1), "Pub", 5);
        when(quizzes.findByIdForUpdate(11L)).thenReturn(Optional.of(fresh));
        when(quizzes.findByJoinCode(any())).thenReturn(Optional.empty());

        String first = service.joinCode(11L, ORGANIZER).code();
        String second = service.joinCode(11L, ORGANIZER).code();

        assertTrue(first.matches("[A-HJ-NP-Z2-9]{6}"), first);
        assertEquals(first, second);
    }

    @Test
    void onlyOwnerGetsJoinCode() {
        assertError(() -> service.joinCode(10L, OTHER_ORG), HttpStatus.FORBIDDEN, "form", LiveService.NOT_YOURS);
    }

    // ---------------------------------------------------------------- pridruživanje

    @Test
    void joinCreatesGuestLeaderTeamAndRegistration() {
        User guest = mock(User.class);
        when(guest.getId()).thenReturn(77L);
        when(users.save(any())).thenReturn(guest);
        when(teams.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        LiveService.Joined joined = service.join("abc234", new JoinRequest("  Sove  "), Optional.empty());

        assertEquals(77L, joined.userId());
        assertEquals(new JoinResponse(10L, "Kviz", "Sove"), joined.response());
        ArgumentCaptor<Team> team = ArgumentCaptor.forClass(Team.class);
        verify(teams).saveAndFlush(team.capture());
        assertEquals("Sove", team.getValue().getName());
        assertSame(guest, team.getValue().getLeader());
        verify(quizService).requireFreeSpot(quiz);
        ArgumentCaptor<TeamRegistration> reg = ArgumentCaptor.forClass(TeamRegistration.class);
        verify(registrations).saveAndFlush(reg.capture());
        assertSame(quiz, reg.getValue().getQuiz());
    }

    @Test
    void takenTeamNameIsRejected() {
        when(teams.existsByNameIgnoreCase("Sove")).thenReturn(true);
        assertError(() -> service.join("ABC234", new JoinRequest("Sove"), Optional.empty()),
                HttpStatus.CONFLICT, "teamName", LiveService.TEAM_TAKEN);
        verify(users, never()).save(any());
    }

    @Test
    void cannotJoinOnceQuizHasStarted() {
        quiz.start();
        assertError(() -> service.join("ABC234", new JoinRequest("Sove"), Optional.empty()),
                HttpStatus.CONFLICT, "form", LiveService.NOT_JOINABLE);
    }

    @Test
    void wrongCodeIsRejected() {
        assertError(() -> service.join("XXXXXX", new JoinRequest("Sove"), Optional.empty()),
                HttpStatus.NOT_FOUND, "form", LiveService.BAD_CODE);
    }

    @Test
    void rescanningWithSamePhoneKeepsExistingTeam() {
        quiz.start(); // i nakon početka, jer tim već postoji
        LiveService.Joined joined = service.join("ABC234", new JoinRequest("Drugo ime"), Optional.of(40L));

        assertEquals(40L, joined.userId());
        assertEquals("Kvizaši", joined.response().teamName());
        verify(users, never()).save(any());
    }

    @Test
    void joinInfoShowsTeamOfThisPhone() {
        when(quizzes.countActiveRegistrationsForQuiz(10L)).thenReturn(3L);
        JoinInfoResponse info = service.joinInfo("abc234", Optional.of(40L));
        assertTrue(info.joinable());
        assertEquals(5, info.freeSpots());
        assertEquals("Kvizaši", info.joinedTeam());
    }

    // ---------------------------------------------------------------- odgovori

    @Test
    void choiceAnswerIsStoredWithCorrectness() {
        running(1, false);
        when(answers.findByRegistrationIdAndQuestionId(30L, 5L)).thenReturn(Optional.empty());

        service.answer(10L, new AnswerRequest(5L, 1, null), LEADER);

        ArgumentCaptor<TeamAnswer> saved = ArgumentCaptor.forClass(TeamAnswer.class);
        verify(answers).saveAndFlush(saved.capture());
        assertEquals(1, saved.getValue().getChoice());
        assertTrue(saved.getValue().isCorrect());
    }

    @Test
    void textAnswerIsCheckedLikeOnTheSite() {
        running(2, false);
        when(answers.findByRegistrationIdAndQuestionId(30L, 6L)).thenReturn(Optional.empty());

        service.answer(10L, new AnswerRequest(6L, null, " Jedanaest "), LEADER);

        ArgumentCaptor<TeamAnswer> saved = ArgumentCaptor.forClass(TeamAnswer.class);
        verify(answers).saveAndFlush(saved.capture());
        assertEquals("Jedanaest", saved.getValue().getTextAnswer());
        assertTrue(saved.getValue().isCorrect());
    }

    @Test
    void answerCanBeChangedBeforeReveal() {
        running(1, false);
        TeamAnswer existing = new TeamAnswer(registration, choiceQ);
        existing.answer(0, null, false);
        when(answers.findByRegistrationIdAndQuestionId(30L, 5L)).thenReturn(Optional.of(existing));

        service.answer(10L, new AnswerRequest(5L, 1, null), LEADER);

        assertEquals(1, existing.getChoice());
        assertTrue(existing.isCorrect());
    }

    @Test
    void answerRules() {
        running(1, false);
        assertError(() -> service.answer(10L, new AnswerRequest(6L, null, "x"), LEADER),
                HttpStatus.CONFLICT, "form", LiveService.NOT_CURRENT);
        assertError(() -> service.answer(10L, new AnswerRequest(5L, 4, null), LEADER),
                HttpStatus.BAD_REQUEST, "choice", LiveService.CHOOSE);
        assertError(() -> service.answer(10L, new AnswerRequest(5L, null, null), LEADER),
                HttpStatus.BAD_REQUEST, "choice", LiveService.CHOOSE);
        assertError(() -> service.answer(10L, new AnswerRequest(5L, 1, null), STRANGER),
                HttpStatus.FORBIDDEN, "form", LiveService.NOT_IN_QUIZ);

        quiz.showQuestion(2, false);
        assertError(() -> service.answer(10L, new AnswerRequest(6L, null, "  "), LEADER),
                HttpStatus.BAD_REQUEST, "text", LiveService.TYPE_ANSWER);

        quiz.showQuestion(1, true);
        assertError(() -> service.answer(10L, new AnswerRequest(5L, 1, null), LEADER),
                HttpStatus.CONFLICT, "form", LiveService.ALREADY_REVEALED);
        verify(answers, never()).saveAndFlush(any());
    }

    @Test
    void cannotAnswerBeforeQuizStarts() {
        assertError(() -> service.answer(10L, new AnswerRequest(5L, 1, null), LEADER),
                HttpStatus.CONFLICT, "form", LiveService.NOT_RUNNING);
    }

    // ---------------------------------------------------------------- stanje na mobitelu

    @Test
    void correctAnswerIsHiddenUntilRevealed() {
        running(1, false);
        TeamAnswer mine = new TeamAnswer(registration, choiceQ);
        mine.answer(0, null, false);
        when(answers.findByRegistrationIdAndQuestionId(30L, 5L)).thenReturn(Optional.of(mine));
        when(questions.countByQuizId(10L)).thenReturn(2L);

        LiveStateResponse.Current hidden = service.state(10L, LEADER).current();
        assertEquals(List.of("Zagreb", "Split", "Rijeka", "Osijek"), hidden.answers());
        assertEquals(0, hidden.myChoice());
        assertNull(hidden.correctAnswer());
        assertNull(hidden.myCorrect());

        quiz.showQuestion(1, true);
        LiveStateResponse.Current shown = service.state(10L, LEADER).current();
        assertEquals(1, shown.correctAnswer());
        assertFalse(shown.myCorrect());
    }

    @Test
    void noQuestionBeforePresentationStarts() {
        quiz.start();
        assertNull(service.state(10L, LEADER).current());
    }

    // ---------------------------------------------------------------- prezentacija

    @Test
    void revealingAnswerGivesPointsToTeamsThatAnswered() {
        running(1, false);
        TeamRegistration other = mock(TeamRegistration.class);
        when(other.isActive()).thenReturn(true);
        TeamAnswer right = new TeamAnswer(registration, choiceQ);
        right.answer(1, null, true);
        TeamAnswer wrong = new TeamAnswer(other, choiceQ);
        wrong.answer(0, null, false);
        when(answers.findByQuestionId(5L)).thenReturn(List.of(right, wrong));
        when(answers.countByQuestionId(5L)).thenReturn(2L);
        when(quizzes.countActiveRegistrationsForQuiz(10L)).thenReturn(3L);

        LiveStatsResponse stats = service.present(10L, new PresentRequest(1L, true), ORGANIZER);

        verify(scoreService).recordAutomatic(registration, choiceQ, BigDecimal.valueOf(2));
        verify(scoreService).recordAutomatic(other, choiceQ, BigDecimal.ZERO);
        assertEquals(new LiveStatsResponse(1L, true, 2, 3), stats);
        assertTrue(quiz.isAnswerRevealed());
    }

    @Test
    void showingQuestionWithoutRevealGivesNoPoints() {
        running(1, true);
        service.present(10L, new PresentRequest(2L, false), ORGANIZER);
        assertEquals(2L, quiz.getCurrentPosition());
        assertFalse(quiz.isAnswerRevealed());
        verifyNoInteractions(scoreService);
    }

    @Test
    void presentRules() {
        assertError(() -> service.present(10L, new PresentRequest(1L, false), ORGANIZER),
                HttpStatus.CONFLICT, "form", LiveService.NOT_RUNNING);
        quiz.start();
        assertError(() -> service.present(10L, new PresentRequest(1L, false), OTHER_ORG),
                HttpStatus.FORBIDDEN, "form", LiveService.NOT_YOURS);
        assertError(() -> service.present(10L, new PresentRequest(9L, false), ORGANIZER),
                HttpStatus.NOT_FOUND, "form", LiveService.NO_SUCH_QUESTION);
    }
}
