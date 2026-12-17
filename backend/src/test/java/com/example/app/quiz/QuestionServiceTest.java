package com.example.app.quiz;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.category.Category;
import com.example.app.category.CategoryRepository;
import com.example.app.user.Role;
import com.example.app.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class QuestionServiceTest {

    private static final CurrentUser ORGANIZER = new CurrentUser(2L, "Organizer Test", "organizer", "org@example.com", Role.ORGANIZER);
    private static final CurrentUser OTHER = new CurrentUser(5L, "Drugi", "drugi", "drugi@example.com", Role.ORGANIZER);
    private static final List<String> ANSWERS = List.of("Zagreb", "Split", "Rijeka", "Osijek");
    private static final Category CATEGORY = new Category("Geografija");

    private QuizRepository quizzes;
    private QuestionRepository questions;
    private CategoryRepository categories;
    private User organizerEntity;
    private Quiz quiz;
    private QuestionService service;

    @BeforeEach
    void setUp() {
        quizzes = mock(QuizRepository.class);
        questions = mock(QuestionRepository.class);
        organizerEntity = mock(User.class);
        when(organizerEntity.getId()).thenReturn(2L);
        quiz = new Quiz(organizerEntity, "Kviz", null, OffsetDateTime.now().plusDays(7), "Pub", 8);
        when(quizzes.findById(10L)).thenReturn(Optional.of(quiz));
        when(quizzes.findByIdForUpdate(10L)).thenReturn(Optional.of(quiz));
        when(questions.save(any(Question.class))).thenAnswer(inv -> inv.getArgument(0));
        categories = mock(CategoryRepository.class);
        when(categories.findById(1L)).thenReturn(Optional.of(CATEGORY));
        service = new QuestionService(quizzes, questions, categories);
    }

    private Question saved() {
        ArgumentCaptor<Question> captor = ArgumentCaptor.forClass(Question.class);
        verify(questions).save(captor.capture());
        return captor.getValue();
    }

    private static void assertFailure(FieldErrorsException e, HttpStatus status, String field, String message) {
        assertEquals(status, e.getStatus());
        assertEquals(Map.of(field, message), e.getErrors());
    }

    @Test
    void questionIsSavedWithFourAnswersAndOneMarkedCorrect() {
        QuestionResponse response = service.add(10L,
                new QuestionRequest("  Glavni grad Hrvatske?  ", ANSWERS, 0, 1L), ORGANIZER);

        Question q = saved();
        assertSame(quiz, q.getQuiz());
        assertEquals("Glavni grad Hrvatske?", q.getText());
        assertEquals(ANSWERS, q.getOptions().stream().map(AnswerOption::getText).toList());
        assertEquals(List.of((short) 1, (short) 2, (short) 3, (short) 4),
                q.getOptions().stream().map(AnswerOption::getPosition).toList());
        assertEquals(List.of(true, false, false, false),
                q.getOptions().stream().map(AnswerOption::isCorrect).toList());
        assertEquals(0, response.correctAnswer());
        assertEquals(ANSWERS, response.answers());
    }

    @Test
    void textQuestionIsSavedWithCorrectAnswerAndNoOptions() {
        QuestionResponse response = service.add(10L,
                QuestionRequest.text(" Grad na Dravi? ", "  Osijek ", 1L), ORGANIZER);

        Question q = saved();
        assertEquals(Question.TEXT, q.getType());
        assertEquals("Grad na Dravi?", q.getText());
        assertEquals("Osijek", q.getTextAnswer());
        assertTrue(q.getOptions().isEmpty());
        assertEquals(Question.TEXT, response.type());
        assertEquals("Osijek", response.textAnswer());
        assertEquals(-1, response.correctAnswer());
    }

    @Test
    void choiceQuestionCanBecomeTextQuestionAndBack() {
        Question q = new Question(quiz, CATEGORY, "P?", 1, ANSWERS, 0);
        when(questions.findByIdAndQuizId(7L, 10L)).thenReturn(Optional.of(q));

        service.update(10L, 7L, QuestionRequest.text("P?", "Zagreb", 1L), ORGANIZER);

        assertEquals(Question.TEXT, q.getType());
        assertEquals("Zagreb", q.getTextAnswer());
        assertTrue(q.getOptions().isEmpty(), "ponuđeni odgovori se brišu");

        service.update(10L, 7L, new QuestionRequest("P?", ANSWERS, 3, 1L), ORGANIZER);

        assertEquals(Question.CHOICE, q.getType());
        assertNull(q.getTextAnswer());
        assertEquals(ANSWERS, q.getOptions().stream().map(AnswerOption::getText).toList());
        assertTrue(q.getOptions().get(3).isCorrect());
    }

    // ---- težina pitanja ----

    @Test
    void difficultyIsSavedWithNewQuestionAndIsOptional() {
        QuestionResponse response = service.add(10L,
                new QuestionRequest("P?", ANSWERS, 0, 1L).withDifficulty(Question.ELEMENTARY), ORGANIZER);

        assertEquals(Question.ELEMENTARY, saved().getDifficulty());
        assertEquals(Question.ELEMENTARY, response.difficulty());

        QuestionResponse without = service.add(10L, QuestionRequest.text("P2?", "Osijek", 1L), ORGANIZER);
        assertNull(without.difficulty());
    }

    @Test
    void editChangesDifficultyOfBothQuestionTypes() {
        Question q = new Question(quiz, CATEGORY, "P?", 1, ANSWERS, 0);
        when(questions.findByIdAndQuizId(7L, 10L)).thenReturn(Optional.of(q));

        QuestionResponse response = service.update(10L, 7L,
                new QuestionRequest("P?", ANSWERS, 0, 1L).withDifficulty(Question.UNIVERSITY), ORGANIZER);
        assertEquals(Question.UNIVERSITY, q.getDifficulty());
        assertEquals(Question.UNIVERSITY, response.difficulty());

        service.update(10L, 7L, QuestionRequest.text("P?", "Zagreb", 1L).withDifficulty(Question.HIGH_SCHOOL), ORGANIZER);
        assertEquals(Question.HIGH_SCHOOL, q.getDifficulty());

        service.update(10L, 7L, QuestionRequest.text("P?", "Zagreb", 1L), ORGANIZER);
        assertNull(q.getDifficulty(), "težina se može i ukloniti");
    }

    @Test
    void copyKeepsDifficulty() {
        Question source = new Question(quiz, CATEGORY, "Grad na Dravi?", 1, "Osijek");
        source.changeDifficulty(Question.HIGH_SCHOOL);
        source(source);

        service.copy(10L, 50L, ORGANIZER);

        assertEquals(Question.HIGH_SCHOOL, saved().getDifficulty());
    }

    // ---- kopiranje pitanja iz popisa kategorije ----

    private Question source(Question q) {
        when(questions.findWithOptionsById(50L)).thenReturn(Optional.of(q));
        return q;
    }

    @Test
    void choiceQuestionIsCopiedToEndOfOwnQuiz() {
        Quiz other = new Quiz(mock(User.class), "Tuđi kviz", null, OffsetDateTime.now().plusDays(2), "Bar", 8);
        source(new Question(other, CATEGORY, "Glavni grad Hrvatske?", 2, ANSWERS, 0));
        when(questions.maxPosition(10L)).thenReturn(4L);

        QuestionResponse response = service.copy(10L, 50L, ORGANIZER);

        Question copy = saved();
        assertSame(quiz, copy.getQuiz());
        assertSame(CATEGORY, copy.getCategory());
        assertEquals(5L, copy.getPosition());
        assertEquals("Glavni grad Hrvatske?", copy.getText());
        assertEquals(ANSWERS, copy.getOptions().stream().map(AnswerOption::getText).toList());
        assertEquals(0, response.correctAnswer());
    }

    @Test
    void textQuestionIsCopiedWithItsAnswer() {
        source(new Question(quiz, CATEGORY, "Grad na Dravi?", 1, "Osijek"));

        service.copy(10L, 50L, ORGANIZER);

        Question copy = saved();
        assertEquals(Question.TEXT, copy.getType());
        assertEquals("Osijek", copy.getTextAnswer());
    }

    @Test
    void sameQuestionCannotBeCopiedTwiceIntoQuiz() {
        source(new Question(quiz, CATEGORY, "Grad na Dravi?", 1, "Osijek"));
        when(questions.existsByQuizIdAndTextIgnoreCase(10L, "Grad na Dravi?")).thenReturn(true);

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.copy(10L, 50L, ORGANIZER));

        assertFailure(e, HttpStatus.CONFLICT, "form", QuestionService.ALREADY_IN_QUIZ);
        verify(questions, never()).save(any());
    }

    @Test
    void copyNeedsOwnEditableQuiz() {
        source(new Question(quiz, CATEGORY, "Grad na Dravi?", 1, "Osijek"));

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.copy(10L, 50L, OTHER));

        assertFailure(e, HttpStatus.FORBIDDEN, "form", QuestionService.NOT_YOURS);
        verify(questions, never()).save(any());
    }

    @Test
    void missingSourceQuestionIsNotFound() {
        when(questions.findWithOptionsById(99L)).thenReturn(Optional.empty());

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.copy(10L, 99L, ORGANIZER));

        assertFailure(e, HttpStatus.NOT_FOUND, "form", QuestionService.QUESTION_NOT_FOUND);
    }

    @Test
    void newQuestionGoesAfterExistingOnes() {
        when(questions.maxPosition(10L)).thenReturn(3L);

        QuestionResponse response = service.add(10L, new QuestionRequest("P?", ANSWERS, 2, 1L), ORGANIZER);

        assertEquals(4L, saved().getPosition());
        assertEquals(4L, response.position());
        assertEquals(2, response.correctAnswer());
    }

    @Test
    void answersAreTrimmed() {
        service.add(10L, new QuestionRequest("P?", List.of(" a ", "b", "c", " d"), 1, 1L), ORGANIZER);

        assertEquals(List.of("a", "b", "c", "d"), saved().getOptions().stream().map(AnswerOption::getText).toList());
    }

    @Test
    void duplicateAnswersAreRejected() {
        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.add(10L,
                new QuestionRequest("P?", List.of("Zagreb", "split", "Split ", "Osijek"), 0, 1L), ORGANIZER));

        assertFailure(e, HttpStatus.BAD_REQUEST, "answers", QuestionService.DUPLICATE_ANSWERS);
        verify(questions, never()).save(any());
    }

    @Test
    void unknownQuizIsNotFound() {
        when(quizzes.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.add(99L, new QuestionRequest("P?", ANSWERS, 0, 1L), ORGANIZER));

        assertFailure(e, HttpStatus.NOT_FOUND, "form", QuizService.NOT_FOUND);
    }

    @Test
    void organizerCannotAddQuestionsToSomeoneElsesQuiz() {
        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.add(10L, new QuestionRequest("P?", ANSWERS, 0, 1L), OTHER));

        assertFailure(e, HttpStatus.FORBIDDEN, "form", QuestionService.NOT_YOURS);
        verify(questions, never()).save(any());
    }

    @Test
    void cancelledQuizCannotGetNewQuestions() {
        quiz.cancel();

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.add(10L, new QuestionRequest("P?", ANSWERS, 0, 1L), ORGANIZER));

        assertFailure(e, HttpStatus.CONFLICT, "form", QuestionService.NOT_EDITABLE);
        verify(questions, never()).save(any());
    }

    @Test
    void startedQuizCannotGetNewQuestionsEvenIfStillMarkedOpen() {
        Quiz started = new Quiz(organizerEntity, "Kviz", null, OffsetDateTime.now().minusMinutes(5), "Pub", 8);
        when(quizzes.findByIdForUpdate(11L)).thenReturn(Optional.of(started));

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.add(11L, new QuestionRequest("P?", ANSWERS, 0, 1L), ORGANIZER));

        assertFailure(e, HttpStatus.CONFLICT, "form", QuestionService.NOT_EDITABLE);
    }

    @Test
    void listReturnsQuizAndQuestionsInOrder() {
        when(questions.findByQuizIdOrderByPositionAsc(10L)).thenReturn(List.of(
                new Question(quiz, CATEGORY, "Prvo?", 1, ANSWERS, 3),
                new Question(quiz, CATEGORY, "Drugo?", 2, ANSWERS, 1)));

        QuizQuestionsResponse response = service.list(10L, ORGANIZER);

        assertEquals("Kviz", response.quiz().name());
        assertEquals(List.of("Prvo?", "Drugo?"), response.questions().stream().map(QuestionResponse::text).toList());
        assertEquals(List.of(3, 1), response.questions().stream().map(QuestionResponse::correctAnswer).toList());
    }

    // ---- uređivanje i brisanje ----

    private Question existingQuestion(long id, long position, int correct) {
        Question q = new Question(quiz, CATEGORY, "Pitanje " + position, position, ANSWERS, correct);
        when(questions.findByIdAndQuizId(id, 10L)).thenReturn(Optional.of(q));
        return q;
    }

    @Test
    void editChangesTextAnswersAndCorrectAnswer() {
        Question q = existingQuestion(7L, 1, 0);

        QuestionResponse response = service.update(10L, 7L,
                new QuestionRequest(" Novo? ", List.of("a", " b ", "c", "d"), 2, 1L), ORGANIZER);

        assertEquals("Novo?", q.getText());
        assertEquals(List.of("a", "b", "c", "d"), q.getOptions().stream().map(AnswerOption::getText).toList());
        assertEquals(List.of(false, false, true, false), q.getOptions().stream().map(AnswerOption::isCorrect).toList());
        assertEquals(2, response.correctAnswer());
        assertEquals(1L, q.getPosition());
    }

    @Test
    void oldCorrectMarkIsSavedBeforeTheNewOne() {
        Question q = existingQuestion(7L, 1, 0);
        doAnswer(inv -> {
            assertTrue(q.getOptions().stream().noneMatch(AnswerOption::isCorrect));
            return null;
        }).when(questions).flush();

        service.update(10L, 7L, new QuestionRequest("P?", ANSWERS, 3, 1L), ORGANIZER);

        verify(questions).flush();
        assertTrue(q.getOptions().get(3).isCorrect());
    }

    @Test
    void editAddsAnswersMissingFromQuestionsStoredBeforeV4() {
        Question q = existingQuestion(7L, 1, 0);
        q.getOptions().clear();

        QuestionResponse response = service.update(10L, 7L, new QuestionRequest("P?", ANSWERS, 1, 1L), ORGANIZER);

        assertEquals(ANSWERS, response.answers());
        assertEquals(1, response.correctAnswer());
        assertEquals(List.of((short) 1, (short) 2, (short) 3, (short) 4),
                q.getOptions().stream().map(AnswerOption::getPosition).toList());
    }

    @Test
    void editingUnknownQuestionIsNotFound() {
        when(questions.findByIdAndQuizId(99L, 10L)).thenReturn(Optional.empty());

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.update(10L, 99L, new QuestionRequest("P?", ANSWERS, 0, 1L), ORGANIZER));

        assertFailure(e, HttpStatus.NOT_FOUND, "form", QuestionService.QUESTION_NOT_FOUND);
    }

    @Test
    void editRejectsDuplicateAnswers() {
        Question q = existingQuestion(7L, 1, 0);

        assertThrows(FieldErrorsException.class, () -> service.update(10L, 7L,
                new QuestionRequest("P?", List.of("a", "a", "c", "d"), 0, 1L), ORGANIZER));

        assertEquals("Pitanje 1", q.getText());
    }

    @Test
    void deleteRemovesQuestionAndRenumbersTheOnesAfterIt() {
        Question first = new Question(quiz, CATEGORY, "1", 1, ANSWERS, 0);
        Question deleted = existingQuestion(7L, 2, 0);
        Question third = new Question(quiz, CATEGORY, "3", 3, ANSWERS, 0);
        Question fourth = new Question(quiz, CATEGORY, "4", 4, ANSWERS, 0);
        when(questions.findByQuizIdOrderByPositionAsc(10L)).thenReturn(List.of(first, third, fourth));

        service.delete(10L, 7L, ORGANIZER);

        verify(questions).delete(deleted);
        assertEquals(List.of(1L, 2L, 3L), List.of(first.getPosition(), third.getPosition(), fourth.getPosition()));
    }

    @Test
    void questionsOfCancelledQuizCannotBeEditedOrDeleted() {
        existingQuestion(7L, 1, 0);
        quiz.cancel();

        FieldErrorsException edit = assertThrows(FieldErrorsException.class,
                () -> service.update(10L, 7L, new QuestionRequest("P?", ANSWERS, 0, 1L), ORGANIZER));
        FieldErrorsException delete = assertThrows(FieldErrorsException.class,
                () -> service.delete(10L, 7L, ORGANIZER));

        assertFailure(edit, HttpStatus.CONFLICT, "form", QuestionService.NOT_EDITABLE);
        assertFailure(delete, HttpStatus.CONFLICT, "form", QuestionService.NOT_EDITABLE);
        verify(questions, never()).delete(any());
    }

    @Test
    void organizerCannotDeleteQuestionFromSomeoneElsesQuiz() {
        existingQuestion(7L, 1, 0);

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.delete(10L, 7L, OTHER));

        assertFailure(e, HttpStatus.FORBIDDEN, "form", QuestionService.NOT_YOURS);
        verify(questions, never()).delete(any());
    }

    @Test
    void organizerCannotSeeQuestionsOfSomeoneElsesQuiz() {
        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.list(10L, OTHER));

        assertFailure(e, HttpStatus.FORBIDDEN, "form", QuestionService.NOT_YOURS);
        verify(questions, never()).findByQuizIdOrderByPositionAsc(any());
    }

    // ---- kategorije (T-16) ----

    @Test
    void questionIsSavedInChosenCategory() {
        QuestionResponse response = service.add(10L, new QuestionRequest("P?", ANSWERS, 0, 1L), ORGANIZER);

        assertSame(CATEGORY, saved().getCategory());
        assertEquals("Geografija", response.categoryName());
    }

    @Test
    void unknownCategoryIsRejected() {
        when(categories.findById(42L)).thenReturn(Optional.empty());

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.add(10L, new QuestionRequest("P?", ANSWERS, 0, 42L), ORGANIZER));

        assertFailure(e, HttpStatus.BAD_REQUEST, "categoryId", QuestionService.UNKNOWN_CATEGORY);
        verify(questions, never()).save(any());
    }

    @Test
    void editingCanMoveQuestionToAnotherCategory() {
        com.example.app.category.Category sport = new com.example.app.category.Category("Sport");
        when(categories.findById(2L)).thenReturn(Optional.of(sport));
        Question question = new Question(quiz, CATEGORY, "P?", 1, ANSWERS, 0);
        when(questions.findByIdAndQuizId(7L, 10L)).thenReturn(Optional.of(question));

        QuestionResponse response = service.update(10L, 7L, new QuestionRequest("P?", ANSWERS, 0, 2L), ORGANIZER);

        assertSame(sport, question.getCategory());
        assertEquals("Sport", response.categoryName());
    }
}
