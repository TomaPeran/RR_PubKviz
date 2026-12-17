package com.example.app.category;

import com.example.app.auth.FieldErrorsException;
import com.example.app.quiz.Question;
import com.example.app.quiz.Quiz;
import com.example.app.user.Role;
import com.example.app.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CategoryServiceTest {

    private CategoryRepository categories;
    private CategoryService service;

    @BeforeEach
    void setUp() {
        categories = mock(CategoryRepository.class);
        when(categories.saveAndFlush(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));
        service = new CategoryService(categories);
    }

    private static void assertFailure(FieldErrorsException e, HttpStatus status, String field, String message) {
        assertEquals(status, e.getStatus());
        assertEquals(Map.of(field, message), e.getErrors());
    }

    @Test
    void questionsShowTextAndCorrectAnswerOfBothTypes() {
        User organizer = new User("Ana Org", "ana", "ana@example.com", "hash", new Role(Role.ORGANIZER));
        Category science = new Category("Znanost");
        Quiz quiz = new Quiz(organizer, "Pub kviz", null, OffsetDateTime.parse("2026-12-20T20:00:00+01:00"), "Pub", 8);
        when(categories.findById(7L)).thenReturn(Optional.of(science));
        when(categories.findQuestions(7L)).thenReturn(List.of(
                new Question(quiz, science, "Kemijski znak za zlato?", 3, "Au"),
                new Question(quiz, science, "Najlakši element?", 4, List.of("Helij", "Vodik", "Litij", "Ugljik"), 1)));

        CategoryQuestionsResponse response = service.questions(7L);

        assertEquals("Znanost", response.categoryName());
        assertEquals(List.of("Kemijski znak za zlato?", "Najlakši element?"),
                response.questions().stream().map(CategoryQuestionsResponse.Item::text).toList());
        assertEquals(List.of("Au", "Vodik"),
                response.questions().stream().map(CategoryQuestionsResponse.Item::correctAnswer).toList());
        assertEquals(Question.TEXT, response.questions().get(0).type());
    }

    @Test
    void copiesOfSameQuestionAreShownOnce() {
        Category science = new Category("Znanost");
        Quiz a = new Quiz(mock(User.class), "A", null, OffsetDateTime.now(), "Pub", 8);
        Quiz b = new Quiz(mock(User.class), "B", null, OffsetDateTime.now(), "Pub", 8);
        when(categories.findById(7L)).thenReturn(Optional.of(science));
        when(categories.findQuestions(7L)).thenReturn(List.of(
                new Question(a, science, "Kemijski znak za zlato?", 1, "Au"),
                new Question(b, science, "kemijski znak za zlato? ", 3, "AU"),
                new Question(b, science, "Kemijski znak za zlato?", 4, "Ag")));

        List<CategoryQuestionsResponse.Item> items = service.questions(7L).questions();

        assertEquals(List.of("Au", "Ag"), items.stream().map(CategoryQuestionsResponse.Item::correctAnswer).toList());
    }

    @Test
    void questionsOfMissingCategoryAreNotFound() {
        when(categories.findById(99L)).thenReturn(Optional.empty());

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.questions(99L));

        assertFailure(e, HttpStatus.NOT_FOUND, "form", CategoryService.NOT_FOUND);
    }

    private static Map<String, Long> counts(long elementary, long highSchool, long university, long none) {
        return Map.of(Question.ELEMENTARY, elementary, Question.HIGH_SCHOOL, highSchool,
                Question.UNIVERSITY, university, CategoryResponse.NO_DIFFICULTY, none);
    }

    /** Težina se postavlja samo kroz QuestionService (paket quiz), pa je ovdje glumi spy. */
    private static Question withDifficulty(Question q, String difficulty) {
        Question spy = spy(q);
        doReturn(difficulty).when(spy).getDifficulty();
        return spy;
    }

    @Test
    void listCountsShownQuestionsInTotalAndPerDifficulty() {
        Category history = spy(new Category("Povijest"));
        Category sport = spy(new Category("Sport"));
        doReturn(1L).when(history).getId();
        doReturn(2L).when(sport).getId();
        Quiz a = new Quiz(mock(User.class), "A", null, OffsetDateTime.now(), "Pub", 8);
        Quiz b = new Quiz(mock(User.class), "B", null, OffsetDateTime.now(), "Pub", 8);
        when(categories.findAllByName()).thenReturn(List.of(history, sport));
        List<Question> questions = List.of(
                withDifficulty(new Question(a, history, "Godina pada Vukovara?", 1, "1991"), Question.ELEMENTARY),
                withDifficulty(new Question(b, history, "Godina pada Vukovara?", 1, "1991"), Question.ELEMENTARY),
                withDifficulty(new Question(a, history, "Prvi hrvatski kralj?", 2, "Tomislav"), Question.ELEMENTARY),
                withDifficulty(new Question(a, history, "Godina Bitke kod Siska?", 3, "1593"), Question.UNIVERSITY),
                new Question(a, history, "Gdje je okrunjen Tomislav?", 4, "Duvanjsko polje"));
        when(categories.findAllQuestions()).thenReturn(questions);

        List<CategoryResponse> list = service.list();

        // Kopija pitanja o Vukovaru (kviz B) broji se jednom, kao što se i prikazuje jednom.
        assertEquals(List.of(new CategoryResponse(1L, "Povijest", 4, counts(2, 0, 1, 1)),
                new CategoryResponse(2L, "Sport", 0, counts(0, 0, 0, 0))), list);
    }

    @Test
    void allQuestionsAreGroupedByCategoryWithCopiesShownOnce() {
        Category science = spy(new Category("Znanost"));
        Category sport = spy(new Category("Sport"));
        doReturn(1L).when(science).getId();
        doReturn(2L).when(sport).getId();
        Quiz a = new Quiz(mock(User.class), "A", null, OffsetDateTime.now(), "Pub", 8);
        Quiz b = new Quiz(mock(User.class), "B", null, OffsetDateTime.now(), "Pub", 8);
        List<Question> questions = List.of(
                new Question(a, sport, "Koliko igrača ima nogometna momčad?", 2, "11"),
                withDifficulty(new Question(a, science, "Kemijski znak za zlato?", 1, "Au"), Question.HIGH_SCHOOL),
                new Question(b, science, "Kemijski znak za zlato?", 1, "Au"));
        when(categories.findAllQuestions()).thenReturn(questions);

        List<CategoryQuestionsResponse> all = service.allQuestions();

        assertEquals(List.of("Sport", "Znanost"), all.stream().map(CategoryQuestionsResponse::categoryName).toList());
        assertEquals(1, all.get(1).questions().size(), "kopija u kvizu B prikazuje se jednom");
        assertEquals(Question.HIGH_SCHOOL, all.get(1).questions().get(0).difficulty());
    }

    @Test
    void organizerAddsCategoryWithTrimmedName() {
        CategoryResponse created = service.create(new CategoryRequest("  Znanost  "));

        assertEquals("Znanost", created.name());
        assertEquals(0, created.questionCount());
        assertEquals(counts(0, 0, 0, 0), created.difficultyCounts());
    }

    @Test
    void nameMustBeUniqueIgnoringCase() {
        when(categories.existsByNameIgnoreCase("povijest")).thenReturn(true);

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.create(new CategoryRequest("povijest")));

        assertFailure(e, HttpStatus.CONFLICT, "name", CategoryService.NAME_TAKEN);
        verify(categories, never()).saveAndFlush(any());
    }

    @Test
    void nameTakenConcurrentlyIsReportedAsTaken() {
        when(categories.saveAndFlush(any(Category.class))).thenThrow(new DataIntegrityViolationException("uq_category_name_lower"));

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.create(new CategoryRequest("Znanost")));

        assertFailure(e, HttpStatus.CONFLICT, "name", CategoryService.NAME_TAKEN);
    }

    @Test
    void organizerRenamesCategoryAndQuestionsStayInIt() {
        Category category = new Category("Povjest");
        Quiz quiz = new Quiz(mock(User.class), "A", null, OffsetDateTime.now(), "Pub", 8);
        when(categories.findById(1L)).thenReturn(Optional.of(category));
        List<Question> questions = List.of(
                withDifficulty(new Question(quiz, category, "Prvi hrvatski kralj?", 1, "Tomislav"), Question.HIGH_SCHOOL),
                new Question(quiz, category, "Godina pada Vukovara?", 2, "1991"));
        when(categories.findQuestions(1L)).thenReturn(questions);

        CategoryResponse renamed = service.rename(1L, new CategoryRequest(" Povijest "));

        assertEquals("Povijest", category.getName());
        assertEquals(2, renamed.questionCount());
        assertEquals(counts(0, 1, 0, 1), renamed.difficultyCounts());
    }

    @Test
    void renameToAnotherCategorysNameIsRejected() {
        Category category = new Category("Sport");
        when(categories.findById(1L)).thenReturn(Optional.of(category));
        when(categories.existsByNameIgnoreCaseAndIdNot("Povijest", 1L)).thenReturn(true);

        FieldErrorsException e = assertThrows(FieldErrorsException.class,
                () -> service.rename(1L, new CategoryRequest("Povijest")));

        assertFailure(e, HttpStatus.CONFLICT, "name", CategoryService.NAME_TAKEN);
        assertEquals("Sport", category.getName());
    }

    @Test
    void unusedCategoryCanBeDeleted() {
        Category category = new Category("Znanost");
        when(categories.findById(1L)).thenReturn(Optional.of(category));

        service.delete(1L);

        verify(categories).delete(category);
    }

    @Test
    void categoryUsedByQuestionsCannotBeDeleted() {
        when(categories.findById(1L)).thenReturn(Optional.of(new Category("Povijest")));
        when(categories.countQuestions(1L)).thenReturn(2L);

        FieldErrorsException e = assertThrows(FieldErrorsException.class, () -> service.delete(1L));

        assertFailure(e, HttpStatus.CONFLICT, "form", CategoryService.IN_USE.formatted(2L));
        verify(categories, never()).delete(any());
    }

    @Test
    void unknownCategoryIsNotFound() {
        when(categories.findById(99L)).thenReturn(Optional.empty());

        FieldErrorsException rename = assertThrows(FieldErrorsException.class,
                () -> service.rename(99L, new CategoryRequest("X")));
        FieldErrorsException delete = assertThrows(FieldErrorsException.class, () -> service.delete(99L));

        assertFailure(rename, HttpStatus.NOT_FOUND, "form", CategoryService.NOT_FOUND);
        assertFailure(delete, HttpStatus.NOT_FOUND, "form", CategoryService.NOT_FOUND);
    }
}
