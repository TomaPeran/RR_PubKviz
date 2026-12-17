package com.example.app.category;

import com.example.app.auth.FieldErrorsException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Kategorije pitanja (T-16). Kategorije su zajedničke svim organizatorima, pa ih svaki organizator
 * može dodati, preimenovati i obrisati. Kategorija koju koristi neko pitanje ne može se obrisati.
 */
@Service
public class CategoryService {

    static final String NAME_TAKEN = "Kategorija s tim nazivom već postoji";
    static final String NOT_FOUND = "Kategorija ne postoji";
    static final String IN_USE = "Kategorija se ne može obrisati jer je koriste pitanja (%d). Prvo im promijeni kategoriju.";

    private final CategoryRepository categories;

    public CategoryService(CategoryRepository categories) {
        this.categories = categories;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> list() {
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : categories.countQuestionsPerCategory()) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        return categories.findAllByName().stream()
                .map(c -> CategoryResponse.from(c, counts.getOrDefault(c.getId(), 0L)))
                .toList();
    }

    /**
     * Sva pitanja kategorije, iz svih kvizova, s točnim odgovorom (zajednička banka pitanja organizatora).
     * Dohvaća se pri svakom otvaranju popisa, pa uvijek odgovara trenutnom stanju; 404 ako kategorije nema.
     */
    @Transactional(readOnly = true)
    public CategoryQuestionsResponse questions(Long id) {
        Category category = categories.findById(id)
                .orElseThrow(() -> new FieldErrorsException(HttpStatus.NOT_FOUND, Map.of("form", NOT_FOUND)));
        // Pitanje kopirano u više kvizova prikazuje se jednom (isti tekst, tip i točan odgovor).
        Map<String, CategoryQuestionsResponse.Item> unique = new LinkedHashMap<>();
        for (var question : categories.findQuestions(id)) {
            CategoryQuestionsResponse.Item item = CategoryQuestionsResponse.Item.from(question);
            unique.putIfAbsent(item.sameQuestionKey(), item);
        }
        return new CategoryQuestionsResponse(category.getId(), category.getName(), List.copyOf(unique.values()));
    }

    /** Nova kategorija; naziv je jedinstven bez obzira na velika i mala slova. */
    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.name().trim();
        if (categories.existsByNameIgnoreCase(name)) {
            throw error(HttpStatus.CONFLICT, "name", NAME_TAKEN);
        }
        try {
            return CategoryResponse.from(categories.saveAndFlush(new Category(name)), 0);
        } catch (DataIntegrityViolationException e) {
            // Isti naziv spremljen u međuvremenu iz drugog zahtjeva (indeks uq_category_name_lower).
            throw error(HttpStatus.CONFLICT, "name", NAME_TAKEN);
        }
    }

    /** Preimenovanje; pitanja ostaju u istoj kategoriji. */
    @Transactional
    public CategoryResponse rename(Long id, CategoryRequest request) {
        Category category = find(id);
        String name = request.name().trim();
        if (categories.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw error(HttpStatus.CONFLICT, "name", NAME_TAKEN);
        }
        category.rename(name);
        try {
            categories.flush();
        } catch (DataIntegrityViolationException e) {
            throw error(HttpStatus.CONFLICT, "name", NAME_TAKEN);
        }
        return CategoryResponse.from(category, categories.countQuestions(id));
    }

    /** Brisanje; nije dopušteno dok kategoriju koristi ijedno pitanje. */
    @Transactional
    public void delete(Long id) {
        Category category = find(id);
        long used = categories.countQuestions(id);
        if (used > 0) {
            throw error(HttpStatus.CONFLICT, "form", IN_USE.formatted(used));
        }
        try {
            categories.delete(category);
            categories.flush();
        } catch (DataIntegrityViolationException e) {
            // Pitanje dodano u ovu kategoriju u međuvremenu (question.category_id nema ON DELETE CASCADE).
            throw error(HttpStatus.CONFLICT, "form", IN_USE.formatted(categories.countQuestions(id)));
        }
    }

    private Category find(Long id) {
        return categories.findById(id).orElseThrow(() -> error(HttpStatus.NOT_FOUND, "form", NOT_FOUND));
    }

    private static FieldErrorsException error(HttpStatus status, String field, String message) {
        return new FieldErrorsException(status, Map.of(field, message));
    }
}
