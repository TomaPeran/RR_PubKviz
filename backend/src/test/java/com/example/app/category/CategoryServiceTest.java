package com.example.app.category;

import com.example.app.auth.FieldErrorsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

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
    void listShowsQuestionCountPerCategory() {
        Category history = spy(new Category("Povijest"));
        Category sport = spy(new Category("Sport"));
        doReturn(1L).when(history).getId();
        doReturn(2L).when(sport).getId();
        when(categories.findAllByName()).thenReturn(List.of(history, sport));
        when(categories.countQuestionsPerCategory()).thenReturn(List.<Object[]>of(new Object[]{1L, 3L}));

        List<CategoryResponse> list = service.list();

        assertEquals(List.of(new CategoryResponse(1L, "Povijest", 3), new CategoryResponse(2L, "Sport", 0)), list);
    }

    @Test
    void organizerAddsCategoryWithTrimmedName() {
        CategoryResponse created = service.create(new CategoryRequest("  Znanost  "));

        assertEquals("Znanost", created.name());
        assertEquals(0, created.questionCount());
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
        when(categories.findById(1L)).thenReturn(Optional.of(category));
        when(categories.countQuestions(1L)).thenReturn(4L);

        CategoryResponse renamed = service.rename(1L, new CategoryRequest(" Povijest "));

        assertEquals("Povijest", category.getName());
        assertEquals(4, renamed.questionCount());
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
