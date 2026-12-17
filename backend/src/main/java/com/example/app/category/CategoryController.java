package com.example.app.category;

import com.example.app.auth.RequireRole;
import com.example.app.user.Role;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Kategorije pitanja – samo Organizator. */
@RestController
@RequestMapping("/api/categories")
@RequireRole(Role.ORGANIZER)
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public List<CategoryResponse> list() {
        return categoryService.list();
    }

    /** Sva pitanja svih kategorija s točnim odgovorima (dijelovi "Po težini" i "Sva pitanja"). */
    @GetMapping("/questions")
    public List<CategoryQuestionsResponse> allQuestions() {
        return categoryService.allQuestions();
    }

    /** Pitanja kategorije s točnim odgovorima (padajući popis na stranici kategorija). */
    @GetMapping("/{id}/questions")
    public CategoryQuestionsResponse questions(@PathVariable Long id) {
        return categoryService.questions(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse create(@Valid @RequestBody CategoryRequest request) {
        return categoryService.create(request);
    }

    @PutMapping("/{id}")
    public CategoryResponse rename(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        return categoryService.rename(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        categoryService.delete(id);
    }
}
