package com.example.app.quiz;

import java.util.List;

/**
 * Pitanje kakvog vidi organizator. Pitanje s ponuđenim odgovorima ima odgovore redom i indeks (0–3) točnog;
 * pitanje s upisom ima praznu listu odgovora, {@code correctAnswer} -1 i točan odgovor u {@code textAnswer}.
 * {@code difficulty} je null ako težina nije odabrana.
 */
public record QuestionResponse(
        Long id,
        Long position,
        String text,
        Long points,
        List<String> answers,
        int correctAnswer,
        Long categoryId,
        String categoryName,
        String type,
        String textAnswer,
        String difficulty
) {
    static QuestionResponse from(Question q) {
        List<AnswerOption> options = q.getOptions();
        int correct = -1;
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).isCorrect()) correct = i;
        }
        return new QuestionResponse(q.getId(), q.getPosition(), q.getText(), q.getPoints(),
                options.stream().map(AnswerOption::getText).toList(), correct,
                q.getCategory().getId(), q.getCategory().getName(), q.getType(), q.getTextAnswer(),
                q.getDifficulty());
    }
}
