package com.example.app.category;

import com.example.app.auth.AccessInterceptor;
import com.example.app.auth.AuthController;
import com.example.app.auth.AuthExceptionHandler;
import com.example.app.auth.CurrentUser;
import com.example.app.auth.LoginService;
import com.example.app.user.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Kategorije smije mijenjati samo organizator. */
class CategoryControllerTest {

    private static final CurrentUser ORGANIZER = new CurrentUser(2L, "Organizer Test", "organizer", "org@example.com", Role.ORGANIZER);
    private static final CurrentUser PARTICIPANT = new CurrentUser(3L, "Player One", "player1", "p1@example.com", Role.PARTICIPANT);

    private CategoryService categoryService;
    private MockMvc mvc;

    private static MockHttpSession sessionFor(long userId) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AuthController.SESSION_USER_ID, userId);
        return session;
    }

    @BeforeEach
    void setUp() {
        LoginService loginService = mock(LoginService.class);
        when(loginService.findActive(2L)).thenReturn(Optional.of(ORGANIZER));
        when(loginService.findActive(3L)).thenReturn(Optional.of(PARTICIPANT));
        categoryService = mock(CategoryService.class);
        when(categoryService.create(any())).thenReturn(new CategoryResponse(7L, "Znanost", 0, Map.of()));

        mvc = MockMvcBuilders.standaloneSetup(new CategoryController(categoryService))
                .addInterceptors(new AccessInterceptor(loginService, new ObjectMapper()))
                .setControllerAdvice(new AuthExceptionHandler())
                .build();
    }

    @Test
    void organizerCanAddRenameAndDelete() throws Exception {
        when(categoryService.rename(eq(7L), any())).thenReturn(new CategoryResponse(7L, "Prirodne znanosti", 0, Map.of()));

        mvc.perform(post("/api/categories").session(sessionFor(2))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Znanost\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Znanost"));
        mvc.perform(put("/api/categories/7").session(sessionFor(2))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Prirodne znanosti\"}"))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/categories/7").session(sessionFor(2)))
                .andExpect(status().isNoContent());

        verify(categoryService).create(new CategoryRequest("Znanost"));
        verify(categoryService).rename(7L, new CategoryRequest("Prirodne znanosti"));
        verify(categoryService).delete(7L);
    }

    @Test
    void nameIsRequired() throws Exception {
        mvc.perform(post("/api/categories").session(sessionFor(2))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("Naziv kategorije je obavezan"));
        verifyNoInteractions(categoryService);
    }

    @Test
    void onlyOrganizerCanUseCategories() throws Exception {
        mvc.perform(get("/api/categories")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/categories").session(sessionFor(3))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/categories/7").session(sessionFor(3))).andExpect(status().isForbidden());
        mvc.perform(get("/api/categories/7/questions").session(sessionFor(3))).andExpect(status().isForbidden());
        mvc.perform(get("/api/categories/questions").session(sessionFor(3))).andExpect(status().isForbidden());
        verifyNoInteractions(categoryService);
    }

    @Test
    void organizerSeesAllQuestionsGroupedByCategory() throws Exception {
        when(categoryService.allQuestions()).thenReturn(List.of(new CategoryQuestionsResponse(7L, "Znanost",
                List.of(new CategoryQuestionsResponse.Item(40L, "Kemijski znak za zlato?", "text", "Au", "university")))));

        mvc.perform(get("/api/categories/questions").session(sessionFor(2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].categoryName").value("Znanost"))
                .andExpect(jsonPath("$[0].questions[0].difficulty").value("university"));
    }

    @Test
    void listCarriesCountsPerDifficulty() throws Exception {
        when(categoryService.list()).thenReturn(List.of(new CategoryResponse(7L, "Znanost", 3,
                Map.of("elementary", 1L, "high_school", 0L, "university", 2L, "none", 0L))));

        mvc.perform(get("/api/categories").session(sessionFor(2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].questionCount").value(3))
                .andExpect(jsonPath("$[0].difficultyCounts.university").value(2));
    }

    @Test
    void organizerSeesQuestionsOfCategory() throws Exception {
        when(categoryService.questions(7L)).thenReturn(new CategoryQuestionsResponse(7L, "Znanost",
                List.of(new CategoryQuestionsResponse.Item(40L, "Kemijski znak za zlato?", "text", "Au", "elementary"))));

        mvc.perform(get("/api/categories/7/questions").session(sessionFor(2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].text").value("Kemijski znak za zlato?"))
                .andExpect(jsonPath("$.questions[0].correctAnswer").value("Au"))
                .andExpect(jsonPath("$.questions[0].difficulty").value("elementary"));
    }

}
