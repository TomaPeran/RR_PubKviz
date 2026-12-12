package com.example.app.quiz;

import java.util.List;

/** Pitanje kakvog vidi organizator: odgovori redom i indeks (0–3) točnog odgovora. */
public record QuestionResponse(
        Long id,
        Long position,
        String text,
        Long points,
        List<String> answers,
        int correctAnswer,
        Long categoryId,
        String categoryName
) {
    static QuestionResponse from(Question q) {
        List<AnswerOption> options = q.getOptions();
        int correct = -1;
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).isCorrect()) correct = i;
        }
        return new QuestionResponse(q.getId(), q.getPosition(), q.getText(), q.getPoints(),
                options.stream().map(AnswerOption::getText).toList(), correct,
                q.getCategory().getId(), q.getCategory().getName());
    }
}
