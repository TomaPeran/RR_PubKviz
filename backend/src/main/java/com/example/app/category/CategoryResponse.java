package com.example.app.category;

import com.example.app.quiz.Question;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Kategorija i koliko pitanja ima, ukupno i po težini, brojeći pitanja kako se prikazuju u popisu kategorije.
 * {@code difficultyCounts} uvijek ima sva četiri ključa: tri težine i {@value #NO_DIFFICULTY} za pitanja bez težine.
 */
public record CategoryResponse(Long id, String name, long questionCount, Map<String, Long> difficultyCounts) {

    static final String NO_DIFFICULTY = "none";
    private static final List<String> KEYS =
            List.of(Question.ELEMENTARY, Question.HIGH_SCHOOL, Question.UNIVERSITY, NO_DIFFICULTY);

    static CategoryResponse from(Category c, List<CategoryQuestionsResponse.Item> questions) {
        Map<String, Long> counts = new LinkedHashMap<>();
        KEYS.forEach(k -> counts.put(k, 0L));
        questions.forEach(q -> counts.merge(Objects.requireNonNullElse(q.difficulty(), NO_DIFFICULTY), 1L, Long::sum));
        return new CategoryResponse(c.getId(), c.getName(), questions.size(), counts);
    }
}
