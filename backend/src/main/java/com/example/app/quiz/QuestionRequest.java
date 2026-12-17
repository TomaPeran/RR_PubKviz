package com.example.app.quiz;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Novo ili izmijenjeno pitanje. Tip je {@link Question#CHOICE} (zadano, ako ga nema) ili {@link Question#TEXT}:
 * <ul>
 *   <li>choice: točno četiri ponuđena odgovora i indeks (0–3) točnog odgovora; greška uz pojedini odgovor
 *       dolazi pod ključem "answers[0]" … "answers[3]"</li>
 *   <li>text: točan odgovor u {@code textAnswer}; {@code answers} i {@code correctAnswer} se ne šalju</li>
 * </ul>
 * Pravila koja ovise o tipu provjerava {@link ValidQuestion}. Svako pitanje ima kategoriju (T-16);
 * težina nije obavezna, a ako se pošalje mora biti jedna od tri poznate.
 */
@ValidQuestion
public record QuestionRequest(
        @NotBlank(message = "Tekst pitanja je obavezan")
        @Size(max = 1000, message = "Pitanje može imati najviše 1000 znakova")
        String text,

        List<@NotBlank(message = "Odgovor je obavezan")
             @Size(max = 500, message = "Odgovor može imati najviše 500 znakova") String> answers,

        Integer correctAnswer,

        @NotNull(message = "Odaberi kategoriju")
        Long categoryId,

        String type,

        @Size(max = 100, message = "Točan odgovor može imati najviše 100 znakova")
        String textAnswer,

        /** Težina ({@link Question#ELEMENTARY}, {@link Question#HIGH_SCHOOL}, {@link Question#UNIVERSITY}) ili null. */
        String difficulty
) {
    /** Pitanje s četiri ponuđena odgovora (dosadašnji oblik zahtjeva), bez težine. */
    public QuestionRequest(String text, List<String> answers, Integer correctAnswer, Long categoryId) {
        this(text, answers, correctAnswer, categoryId, null, null, null);
    }

    /** Pitanje s upisom odgovora, bez težine. */
    public static QuestionRequest text(String text, String textAnswer, Long categoryId) {
        return new QuestionRequest(text, null, null, categoryId, Question.TEXT, textAnswer, null);
    }

    /** Isti zahtjev s danom težinom. */
    public QuestionRequest withDifficulty(String difficulty) {
        return new QuestionRequest(text, answers, correctAnswer, categoryId, type, textAnswer, difficulty);
    }

    boolean isText() {
        return Question.TEXT.equals(type);
    }
}
