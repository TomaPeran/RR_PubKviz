package com.example.app.quiz;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Pitanja kviza za prikaz tijekom kviza. {@code organizerView} je true samo za organizatora koji je
 * kreirao kviz; samo tada pitanja imaju točan odgovor ({@code correctAnswer} ili {@code textAnswer}),
 * a ostalima se ta polja uopće ne šalju.
 */
public record QuizPlayResponse(Long quizId, String quizName, boolean organizerView, List<PlayQuestion> questions) {

    /**
     * Pitanje s ponuđenim odgovorima ima {@code answers}. Pitanje s upisom umjesto njih ima {@code answerMask}:
     * točan odgovor u kojem je svako slovo zamijenjeno crticom (vidi {@link TextAnswers#mask}).
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record PlayQuestion(Long id, Long position, String text, String categoryName, String type,
                               List<String> answers, Integer correctAnswer,
                               String answerMask, String textAnswer) {

        /** Pitanje s točnim odgovorom samo ako je {@code withCorrect}. */
        static PlayQuestion from(Question q, boolean withCorrect) {
            if (q.isText()) {
                return new PlayQuestion(q.getId(), q.getPosition(), q.getText(), q.getCategory().getName(),
                        q.getType(), null, null, TextAnswers.mask(q.getTextAnswer()),
                        withCorrect ? q.getTextAnswer() : null);
            }
            List<AnswerOption> options = q.getOptions();
            Integer correct = withCorrect
                    ? IntStream.range(0, options.size()).filter(i -> options.get(i).isCorrect()).boxed().findFirst().orElse(null)
                    : null;
            return new PlayQuestion(q.getId(), q.getPosition(), q.getText(), q.getCategory().getName(), q.getType(),
                    options.stream().map(AnswerOption::getText).toList(), correct, null, null);
        }
    }
}
