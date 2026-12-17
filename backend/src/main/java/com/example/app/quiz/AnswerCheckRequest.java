package com.example.app.quiz;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Odgovor koji je natjecatelj upisao na pitanje s upisom. */
public record AnswerCheckRequest(
        @NotBlank(message = "Upiši odgovor")
        @Size(max = 100, message = "Odgovor može imati najviše 100 znakova")
        String answer
) {}
