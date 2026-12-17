package com.example.app.quiz;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.category.Category;
import com.example.app.user.Role;
import com.example.app.user.User;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class QuizPlayServiceTest {

    private static final CurrentUser ORGANIZER = new CurrentUser(2L, "Organizer Test", "organizer", "org@example.com", Role.ORGANIZER);
    private static final CurrentUser PARTICIPANT = new CurrentUser(3L, "Player One", "player1", "p1@example.com", Role.PARTICIPANT);
    private static final CurrentUser OTHER_ORGANIZER = new CurrentUser(5L, "Drugi", "drugi", "drugi@example.com", Role.ORGANIZER);
    private static final Category CATEGORY = new Category("Geografija");
    private static final List<String> ANSWERS = List.of("Zagreb", "Split", "Rijeka", "Osijek");

    private QuizRepository quizzes;
    private QuestionRepository questions;
    private User organizerEntity;
    private QuizPlayService service;

    @BeforeEach
    void setUp() {
        quizzes = mock(QuizRepository.class);
        questions = mock(QuestionRepository.class);
        organizerEntity = mock(User.class);
        when(organizerEntity.getId()).thenReturn(2L);
        service = new QuizPlayService(quizzes, questions);
    }

    private Quiz quiz(OffsetDateTime startsAt) {
        Quiz quiz = new Quiz(organizerEntity, "Kviz", null, startsAt, "Pub", 8);
        when(quizzes.findById(10L)).thenReturn(Optional.of(quiz));
        when(questions.findByQuizIdOrderByPositionAsc(10L)).thenReturn(List.of(
                new Question(quiz, CATEGORY, "Glavni grad?", 1, ANSWERS, 0),
                new Question(quiz, CATEGORY, "Najveći otok?", 2, ANSWERS, 2)));
        return quiz;
    }

    private static void assertFailure(FieldErrorsException e, HttpStatus status, String message) {
        assertEquals(status, e.getStatus());
        assertEquals(Map.of("form", message), e.getErrors());
    }

    @Test
    void organizerSeesQuestionsInOrderWithCorrectAnswers() {
        quiz(OffsetDateTime.now().plusDays(1)); // i prije početka, za pripremu

        QuizPlayResponse response = service.play(10L, ORGANIZER);

        assertTrue(response.organizerView());
        assertEquals(List.of("Glavni grad?", "Najveći otok?"),
                response.questions().stream().map(QuizPlayResponse.PlayQuestion::text).toList());
        assertEquals(List.of(0, 2),
                response.questions().stream().map(QuizPlayResponse.PlayQuestion::correctAnswer).toList());
        assertEquals("Geografija", response.questions().get(0).categoryName());
    }

    @Test
    void participantSeesStartedQuizWithoutCorrectAnswers() throws Exception {
        quiz(OffsetDateTime.now().minusMinutes(5)).start();

        QuizPlayResponse response = service.play(10L, PARTICIPANT);

        assertFalse(response.organizerView());
        assertEquals(ANSWERS, response.questions().get(0).answers());
        assertTrue(response.questions().stream().allMatch(q -> q.correctAnswer() == null));
        String json = new ObjectMapper().registerModule(new JavaTimeModule()).writeValueAsString(response);
        assertFalse(json.contains("correctAnswer"), json);
    }

    @Test
    void otherOrganizerDoesNotSeeCorrectAnswers() {
        quiz(OffsetDateTime.now().minusMinutes(5)).start();

        QuizPlayResponse response = service.play(10L, OTHER_ORGANIZER);

        assertFalse(response.organizerView());
        assertNull(response.questions().get(0).correctAnswer());
    }

    @Test
    void participantCannotSeeQuestionsBeforeStart() {
        quiz(OffsetDateTime.now().plusHours(1));

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.play(10L, PARTICIPANT));

        assertFailure(e, HttpStatus.CONFLICT, QuizPlayService.NOT_STARTED);
        verify(questions, never()).findByQuizIdOrderByPositionAsc(any());
    }

    @Test
    void participantCannotSeeQuestionsUntilOrganizerStartsQuiz() {
        quiz(OffsetDateTime.now().minusMinutes(5)); // zakazano vrijeme je prošlo, ali kviz nije pokrenut

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.play(10L, PARTICIPANT));

        assertFailure(e, HttpStatus.CONFLICT, QuizPlayService.NOT_STARTED);
    }

    @Test
    void participantCannotSeeQuestionsOfCancelledQuiz() {
        quiz(OffsetDateTime.now().minusMinutes(5)).cancel();

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.play(10L, PARTICIPANT));

        assertFailure(e, HttpStatus.CONFLICT, QuizPlayService.CANCELLED);
    }

    @Test
    void unknownQuizIsNotFound() {
        when(quizzes.findById(99L)).thenReturn(Optional.empty());

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.play(99L, PARTICIPANT));

        assertFailure(e, HttpStatus.NOT_FOUND, QuizService.NOT_FOUND);
    }

    // ---- pitanja s upisom odgovora ----

    private Question textQuestion(Quiz quiz) {
        Question q = new Question(quiz, CATEGORY, "Grad na Dravi?", 3, "Osijek");
        when(questions.findByIdAndQuizId(30L, 10L)).thenReturn(Optional.of(q));
        when(questions.findByQuizIdOrderByPositionAsc(10L)).thenReturn(List.of(q));
        return q;
    }

    @Test
    void participantSeesOnlyMaskOfTextAnswer() throws Exception {
        Quiz quiz = quiz(OffsetDateTime.now().minusMinutes(5));
        quiz.start();
        textQuestion(quiz);

        QuizPlayResponse.PlayQuestion q = service.play(10L, PARTICIPANT).questions().get(0);

        assertEquals(Question.TEXT, q.type());
        assertEquals("______", q.answerMask());
        assertNull(q.textAnswer());
        assertNull(q.answers());
        String json = new ObjectMapper().writeValueAsString(q);
        assertFalse(json.contains("Osijek"), json);
    }

    @Test
    void organizerSeesTextAnswerAndMask() {
        textQuestion(quiz(OffsetDateTime.now().plusDays(1)));

        QuizPlayResponse.PlayQuestion q = service.play(10L, ORGANIZER).questions().get(0);

        assertEquals("Osijek", q.textAnswer());
        assertEquals("______", q.answerMask());
    }

    @Test
    void typedAnswerIsCheckedAgainstCorrectOne() {
        Quiz quiz = quiz(OffsetDateTime.now().minusMinutes(5));
        quiz.start();
        textQuestion(quiz);

        assertTrue(service.check(10L, 30L, " osijek ", PARTICIPANT).correct());
        assertFalse(service.check(10L, 30L, "Vukovar", PARTICIPANT).correct());
    }

    @Test
    void answersCannotBeCheckedBeforeStart() {
        textQuestion(quiz(OffsetDateTime.now().plusHours(1)));

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.check(10L, 30L, "Osijek", PARTICIPANT));

        assertFailure(e, HttpStatus.CONFLICT, QuizPlayService.NOT_STARTED);
    }

    @Test
    void choiceQuestionHasNoTypedAnswerToCheck() {
        Quiz quiz = quiz(OffsetDateTime.now().minusMinutes(5));
        quiz.start();
        when(questions.findByIdAndQuizId(31L, 10L))
                .thenReturn(Optional.of(new Question(quiz, CATEGORY, "Glavni grad?", 1, ANSWERS, 0)));

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.check(10L, 31L, "Zagreb", PARTICIPANT));

        assertFailure(e, HttpStatus.BAD_REQUEST, QuizPlayService.NOT_TEXT_QUESTION);
    }

    @Test
    void questionOfOtherQuizIsNotFound() {
        quiz(OffsetDateTime.now().minusMinutes(5)).start();
        when(questions.findByIdAndQuizId(77L, 10L)).thenReturn(Optional.empty());

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.check(10L, 77L, "Osijek", PARTICIPANT));

        assertFailure(e, HttpStatus.NOT_FOUND, QuestionService.QUESTION_NOT_FOUND);
    }
}
