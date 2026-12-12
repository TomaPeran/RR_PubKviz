package com.example.app.quiz;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Novo ili izmijenjeno pitanje: tekst, točno četiri ponuđena odgovora i indeks (0–3) točnog odgovora.
 * Greška uz pojedini odgovor dolazi pod ključem "answers[0]" … "answers[3]". Svako pitanje ima kategoriju (T-16).
 */
public record QuestionRequest(
        @NotBlank(message = "Tekst pitanja je obavezan")
        @Size(max = 1000, message = "Pitanje može imati najviše 1000 znakova")
        String text,

        @NotNull(message = "Ponuđeni odgovori su obavezni")
        @Size(min = 4, max = 4, message = "Pitanje mora imati točno četiri ponuđena odgovora")
        List<@NotBlank(message = "Odgovor je obavezan")
             @Size(max = 500, message = "Odgovor može imati najviše 500 znakova") String> answers,

        @NotNull(message = "Označi točan odgovor")
        @Min(value = 0, message = "Označi točan odgovor")
        @Max(value = 3, message = "Označi točan odgovor")
        Integer correctAnswer,

        @NotNull(message = "Odaberi kategoriju")
        Long categoryId
) {}
