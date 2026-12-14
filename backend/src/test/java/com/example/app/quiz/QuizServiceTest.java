package com.example.app.quiz;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.user.Role;
import com.example.app.user.User;
import com.example.app.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class QuizServiceTest {

    private static final CurrentUser ORGANIZER = new CurrentUser(2L, "Organizer Test", "organizer", "org@example.com", Role.ORGANIZER);
    private static final OffsetDateTime NEXT_WEEK = OffsetDateTime.now().plusDays(7);

    private QuizRepository quizzes;
    private UserRepository users;
    private User organizerEntity;
    private QuizService service;

    @BeforeEach
    void setUp() {
        quizzes = mock(QuizRepository.class);
        users = mock(UserRepository.class);
        organizerEntity = mock(User.class);
        when(organizerEntity.getId()).thenReturn(2L);
        when(users.getReferenceById(2L)).thenReturn(organizerEntity);
        when(quizzes.save(any(Quiz.class))).thenAnswer(inv -> inv.getArgument(0));
        service = new QuizService(quizzes, users);
    }

    private Quiz saved() {
        ArgumentCaptor<Quiz> captor = ArgumentCaptor.forClass(Quiz.class);
        verify(quizzes).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void newQuizIsLinkedToOrganizerWhoCreatedIt() {
        QuizResponse response = service.create(
                new CreateQuizRequest("Božićni kviz", "Opća kultura", NEXT_WEEK, "Pub Cedar", 12L), ORGANIZER);

        assertSame(organizerEntity, saved().getOrganizer());
        assertEquals(2L, response.organizerId());
    }

    @Test
    void newQuizIsOpenForRegistrations() {
        QuizResponse response = service.create(
                new CreateQuizRequest("Kviz", null, NEXT_WEEK, "Pub", 8L), ORGANIZER);

        assertEquals(Quiz.OPEN, saved().getStatus());
        assertEquals("open", response.status());
    }

    @Test
    void textIsTrimmedAndBlankDescriptionStoredAsEmpty() {
        service.create(new CreateQuizRequest("  Kviz  ", "   ", NEXT_WEEK, "  Pub  ", 8L), ORGANIZER);

        Quiz quiz = saved();
        assertEquals("Kviz", quiz.getName());
        assertEquals("Pub", quiz.getLocation());
        assertNull(quiz.getDescription());
        assertEquals(8L, quiz.getMaxTeams());
        assertEquals(NEXT_WEEK, quiz.getStartsAt());
    }

    // ---- otkazivanje kviza ----

    private Quiz existingQuiz() {
        return stored(new Quiz(organizerEntity, "Kviz", null, NEXT_WEEK, "Pub", 8));
    }

    /** Kviz s id 10, i za obično čitanje i za čitanje sa zaključavanjem. */
    private Quiz stored(Quiz quiz) {
        when(quizzes.findById(10L)).thenReturn(Optional.of(quiz));
        when(quizzes.findByIdForUpdate(10L)).thenReturn(Optional.of(quiz));
        return quiz;
    }

    private static void assertFailure(FieldErrorsException e, HttpStatus status, String message) {
        assertEquals(status, e.getStatus());
        assertEquals(Map.of("form", message), e.getErrors());
    }

    @Test
    void organizerCanCancelOwnOpenQuiz() {
        Quiz quiz = existingQuiz();

        QuizResponse response = service.cancel(10L, ORGANIZER);

        verify(quizzes).findByIdForUpdate(10L);
        assertEquals(Quiz.CANCELLED, quiz.getStatus());
        assertEquals("cancelled", response.status());
    }

    @Test
    void unknownQuizIsNotFound() {
        when(quizzes.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.cancel(99L, ORGANIZER));

        assertFailure(e, HttpStatus.NOT_FOUND, QuizService.NOT_FOUND);
    }

    @Test
    void organizerCannotCancelSomeoneElsesQuiz() {
        Quiz quiz = existingQuiz();
        CurrentUser other = new CurrentUser(5L, "Drugi", "drugi", "drugi@example.com", Role.ORGANIZER);

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.cancel(10L, other));

        assertFailure(e, HttpStatus.FORBIDDEN, QuizService.NOT_YOURS);
        assertEquals(Quiz.OPEN, quiz.getStatus());
    }

    @Test
    void alreadyCancelledQuizCannotBeCancelledAgain() {
        Quiz quiz = existingQuiz();
        quiz.cancel();

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.cancel(10L, ORGANIZER));

        assertFailure(e, HttpStatus.CONFLICT, QuizService.ALREADY_CANCELLED);
    }

    @Test
    void quizThatIsNoLongerOpenCannotBeCancelled() throws Exception {
        Quiz quiz = existingQuiz();
        java.lang.reflect.Field status = Quiz.class.getDeclaredField("status");
        status.setAccessible(true);
        status.set(quiz, Quiz.FINISHED);

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.cancel(10L, ORGANIZER));

        assertFailure(e, HttpStatus.CONFLICT, QuizService.NOT_CANCELLABLE);
        assertEquals(Quiz.FINISHED, quiz.getStatus());
    }

    // ---- uređivanje kviza ----

    private static final OffsetDateTime IN_TWO_WEEKS = OffsetDateTime.now().plusDays(14);

    private static CreateQuizRequest edited() {
        return new CreateQuizRequest("  Novi naziv  ", "  ", IN_TWO_WEEKS, "  Novi pub  ", 20L);
    }

    private static void setStatus(Quiz quiz, String value) throws Exception {
        java.lang.reflect.Field status = Quiz.class.getDeclaredField("status");
        status.setAccessible(true);
        status.set(quiz, value);
    }

    @Test
    void organizerCanEditOwnOpenQuiz() {
        Quiz quiz = existingQuiz();

        QuizResponse response = service.update(10L, edited(), ORGANIZER);

        verify(quizzes).findByIdForUpdate(10L);
        assertEquals("Novi naziv", quiz.getName());
        assertNull(quiz.getDescription());
        assertEquals(IN_TWO_WEEKS, quiz.getStartsAt());
        assertEquals("Novi pub", quiz.getLocation());
        assertEquals(20L, quiz.getMaxTeams());
        assertEquals(Quiz.OPEN, quiz.getStatus());
        assertEquals("Novi naziv", response.name());
    }

    @Test
    void organizerCannotEditSomeoneElsesQuiz() {
        Quiz quiz = existingQuiz();
        CurrentUser other = new CurrentUser(5L, "Drugi", "drugi", "drugi@example.com", Role.ORGANIZER);

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.update(10L, edited(), other));

        assertFailure(e, HttpStatus.FORBIDDEN, QuizService.NOT_YOURS_EDIT);
        assertEquals("Kviz", quiz.getName());
    }

    @Test
    void editingUnknownQuizIsNotFound() {
        when(quizzes.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.update(99L, edited(), ORGANIZER));

        assertFailure(e, HttpStatus.NOT_FOUND, QuizService.NOT_FOUND);
    }

    @Test
    void quizThatIsNotOpenCannotBeEdited() throws Exception {
        for (String status : new String[] {Quiz.CANCELLED, Quiz.FINISHED, Quiz.IN_PROGRESS}) {
            Quiz quiz = existingQuiz();
            setStatus(quiz, status);

            FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.update(10L, edited(), ORGANIZER));

            assertFailure(e, HttpStatus.CONFLICT, QuizService.NOT_EDITABLE);
            assertEquals("Kviz", quiz.getName());
        }
    }

    @Test
    void quizWhoseStartTimeHasPassedCannotBeEditedEvenIfStillMarkedOpen() {
        stored(new Quiz(organizerEntity, "Kviz", null, OffsetDateTime.now().minusMinutes(5), "Pub", 8));

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.update(10L, edited(), ORGANIZER));

        assertFailure(e, HttpStatus.CONFLICT, QuizService.NOT_EDITABLE);
    }

    @Test
    void organizerCanLoadOnlyOwnQuizForEditing() {
        existingQuiz();
        CurrentUser other = new CurrentUser(5L, "Drugi", "drugi", "drugi@example.com", Role.ORGANIZER);

        assertEquals("Kviz", service.get(10L, ORGANIZER).name());
        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.get(10L, other));
        assertFailure(e, HttpStatus.FORBIDDEN, QuizService.NOT_YOURS_EDIT);
    }

    // ---- automatsko zatvaranje nakon vremena početka ----

    @Test
    void quizWhoseStartTimeHasPassedCannotBeCancelledEvenIfStillMarkedOpen() {
        Quiz quiz = stored(new Quiz(organizerEntity, "Kviz", null, OffsetDateTime.now().minusMinutes(5), "Pub", 8));

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.cancel(10L, ORGANIZER));

        assertFailure(e, HttpStatus.CONFLICT, QuizService.NOT_CANCELLABLE);
        assertEquals(Quiz.OPEN, quiz.getStatus());
    }

    @Test
    void quizzesNotStartedWithinGraceAreClosedAndCountIsReturned() {
        when(quizzes.closeNotStarted(any(OffsetDateTime.class))).thenReturn(3);

        assertEquals(3, service.closeUnstartedQuizzes());

        ArgumentCaptor<OffsetDateTime> deadline = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(quizzes).closeNotStarted(deadline.capture());
        OffsetDateTime expected = OffsetDateTime.now().minusMinutes(30);
        assertTrue(Math.abs(Duration.between(expected, deadline.getValue()).toSeconds()) < 5,
                "rok je 30 minuta nakon zakazanog početka");
    }

    // ---- pokretanje kviza ----

    private static final CurrentUser OTHER_ORGANIZER = new CurrentUser(5L, "Drugi", "drugi", "drugi@example.com", Role.ORGANIZER);

    /** Kviz id 10 zakazan za startsAt, s danim brojem pitanja i prijavljenih timova. */
    private Quiz startableQuiz(OffsetDateTime startsAt, long questions, long teams) {
        Quiz quiz = stored(new Quiz(organizerEntity, "Kviz", null, startsAt, "Pub", 8));
        when(quizzes.countQuestions(10L)).thenReturn(questions);
        when(quizzes.countActiveRegistrationsForQuiz(10L)).thenReturn(teams);
        return quiz;
    }

    private void assertStartFails(CurrentUser user, HttpStatus status, String message) {
        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.start(10L, user));
        assertEquals(status, e.getStatus());
        assertEquals(Map.of("form", message), e.getErrors());
    }

    @Test
    void organizerStartsQuizAndRegistrationsClose() {
        Quiz quiz = startableQuiz(NEXT_WEEK, 5, 2);

        QuizResponse response = service.start(10L, ORGANIZER);

        assertEquals(Quiz.IN_PROGRESS, quiz.getStatus());
        assertEquals("in_progress", response.status());
        assertFalse(quiz.isChangeable(), "pokrenut kviz ne prima nove prijave");
    }

    @Test
    void quizCanStartWithinThirtyMinutesAfterScheduledTime() {
        Quiz quiz = startableQuiz(OffsetDateTime.now().minusMinutes(29), 1, 1);

        service.start(10L, ORGANIZER);

        assertEquals(Quiz.IN_PROGRESS, quiz.getStatus());
    }

    @Test
    void quizCannotStartMoreThanThirtyMinutesLate() {
        Quiz quiz = startableQuiz(OffsetDateTime.now().minusMinutes(31), 1, 1);

        assertStartFails(ORGANIZER, HttpStatus.CONFLICT, QuizService.START_EXPIRED);
        assertEquals(Quiz.OPEN, quiz.getStatus());
    }

    @Test
    void onlyOwnerCanStartQuiz() {
        Quiz quiz = startableQuiz(NEXT_WEEK, 1, 1);

        assertStartFails(OTHER_ORGANIZER, HttpStatus.FORBIDDEN, QuizService.NOT_YOURS_START);
        assertEquals(Quiz.OPEN, quiz.getStatus());
    }

    @Test
    void quizWithoutQuestionsCannotStart() {
        Quiz quiz = startableQuiz(NEXT_WEEK, 0, 3);

        assertStartFails(ORGANIZER, HttpStatus.CONFLICT, QuizService.NO_QUESTIONS);
        assertEquals(Quiz.OPEN, quiz.getStatus());
    }

    @Test
    void quizWithoutRegisteredTeamsCannotStart() {
        Quiz quiz = startableQuiz(NEXT_WEEK, 4, 0);

        assertStartFails(ORGANIZER, HttpStatus.CONFLICT, QuizService.NO_TEAMS);
        assertEquals(Quiz.OPEN, quiz.getStatus());
    }

    @Test
    void cancelledOrAlreadyStartedQuizCannotStart() {
        Quiz started = startableQuiz(NEXT_WEEK, 1, 1);
        started.start();
        assertStartFails(ORGANIZER, HttpStatus.CONFLICT, QuizService.ALREADY_STARTED);

        startableQuiz(NEXT_WEEK, 1, 1).cancel();
        assertStartFails(ORGANIZER, HttpStatus.CONFLICT, QuizService.ALREADY_CANCELLED);
    }

    // ---- završetak kviza ----

    private void assertFinishFails(CurrentUser user, HttpStatus status, String message) {
        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.finish(10L, user));
        assertEquals(status, e.getStatus());
        assertEquals(Map.of("form", message), e.getErrors());
    }

    @Test
    void organizerFinishesQuizInProgress() {
        Quiz quiz = existingQuiz();
        quiz.start();

        QuizResponse response = service.finish(10L, ORGANIZER);

        assertEquals(Quiz.FINISHED, quiz.getStatus());
        assertEquals("finished", response.status());
    }

    @Test
    void onlyOwnerCanFinishQuiz() {
        Quiz quiz = existingQuiz();
        quiz.start();

        assertFinishFails(OTHER_ORGANIZER, HttpStatus.FORBIDDEN, QuizService.NOT_YOURS_FINISH);
        assertEquals(Quiz.IN_PROGRESS, quiz.getStatus());
    }

    @Test
    void onlyQuizInProgressCanBeFinished() {
        Quiz quiz = existingQuiz();
        assertFinishFails(ORGANIZER, HttpStatus.CONFLICT, QuizService.NOT_STARTED);

        quiz.start();
        quiz.finish();
        assertFinishFails(ORGANIZER, HttpStatus.CONFLICT, QuizService.ALREADY_FINISHED);

        existingQuiz().cancel();
        assertFinishFails(ORGANIZER, HttpStatus.CONFLICT, QuizService.NOT_FINISHABLE);
    }

    // ---- broj timova ----

    @Test
    void maxTeamsCannotBeReducedBelowRegisteredTeams() {
        Quiz quiz = existingQuiz();
        when(quizzes.countActiveRegistrationsForQuiz(10L)).thenReturn(25L);

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.update(10L, edited(), ORGANIZER));

        assertEquals(HttpStatus.CONFLICT, e.getStatus());
        assertEquals(java.util.Map.of("maxTeams", QuizService.BELOW_REGISTERED.formatted(25L)), e.getErrors());
        assertEquals("Kviz", quiz.getName());
    }

    @Test
    void maxTeamsCanBeReducedDownToExactlyRegisteredTeams() {
        Quiz quiz = existingQuiz();
        when(quizzes.countActiveRegistrationsForQuiz(10L)).thenReturn(20L);

        service.update(10L, edited(), ORGANIZER);

        assertEquals(20L, quiz.getMaxTeams());
    }

    @Test
    void fullQuizRejectsNewRegistrations() {
        Quiz quiz = spy(new Quiz(organizerEntity, "Kviz", null, NEXT_WEEK, "Pub", 3));
        doReturn(10L).when(quiz).getId();

        when(quizzes.countActiveRegistrationsForQuiz(10L)).thenReturn(2L);
        assertDoesNotThrow(() -> service.requireFreeSpot(quiz));

        when(quizzes.countActiveRegistrationsForQuiz(10L)).thenReturn(3L);
        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.requireFreeSpot(quiz));
        assertEquals(HttpStatus.CONFLICT, e.getStatus());
        assertEquals(java.util.Map.of("form", QuizService.FULL), e.getErrors());
    }
}
