package com.example.app.quiz;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Pitanja kviza za prikaz tijekom kviza. {@code organizerView} je true samo za organizatora koji je
 * kreirao kviz; samo tada pitanja imaju {@code correctAnswer} (ostalima se to polje uopće ne šalje).
 */
public record QuizPlayResponse(Long quizId, String quizName, boolean organizerView, List<PlayQuestion> questions) {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record PlayQuestion(Long id, Long position, String text, String categoryName,
                               List<String> answers, Integer correctAnswer) {

        /** Pitanje s indeksom točnog odgovora (0–3) samo ako je {@code withCorrect}. */
        static PlayQuestion from(Question q, boolean withCorrect) {
            List<AnswerOption> options = q.getOptions();
            Integer correct = withCorrect
                    ? IntStream.range(0, options.size()).filter(i -> options.get(i).isCorrect()).boxed().findFirst().orElse(null)
                    : null;
            return new PlayQuestion(q.getId(), q.getPosition(), q.getText(), q.getCategory().getName(),
                    options.stream().map(AnswerOption::getText).toList(), correct);
        }
    }
}
