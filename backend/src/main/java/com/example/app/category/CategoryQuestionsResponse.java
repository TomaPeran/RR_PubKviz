package com.example.app.category;

import com.example.app.quiz.AnswerOption;
import com.example.app.quiz.Question;

import java.util.List;
import java.util.Locale;

/**
 * Pitanja jedne kategorije za padajući popis na stranici kategorija: samo tekst pitanja i točan odgovor,
 * da ih organizator može prepoznati i dodati u svoj kviz.
 */
public record CategoryQuestionsResponse(Long categoryId, String categoryName, List<Item> questions) {

    /** {@code correctAnswer} je tekst točnog odgovora, za oba tipa pitanja; {@code difficulty} može biti null. */
    public record Item(Long id, String text, String type, String correctAnswer, String difficulty) {

        static Item from(Question q) {
            String correct = q.isText()
                    ? q.getTextAnswer()
                    : q.getOptions().stream().filter(AnswerOption::isCorrect).map(AnswerOption::getText)
                            .findFirst().orElse(null);
            return new Item(q.getId(), q.getText(), q.getType(), correct, q.getDifficulty());
        }

        /** Jednaka pitanja (npr. kopije u različitim kvizovima) imaju isti ključ. */
        String sameQuestionKey() {
            return String.join("\u0000", type, text.strip().toLowerCase(Locale.ROOT),
                    correctAnswer == null ? "" : correctAnswer.strip().toLowerCase(Locale.ROOT));
        }
    }
}
