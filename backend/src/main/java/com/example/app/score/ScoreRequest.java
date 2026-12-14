package com.example.app.score;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Bodovi jednog tima (prijave) za jedno pitanje. Granice prate stupac score.points NUMERIC(6, 2). */
public record ScoreRequest(
        @NotNull(message = "Odaberi tim")
        Long registrationId,

        @NotNull(message = "Odaberi pitanje")
        Long questionId,

        @NotNull(message = "Upiši bodove")
        @DecimalMin(value = "0", message = "Bodovi moraju biti broj veći ili jednak 0")
        @DecimalMax(value = "9999.99", message = "Bodovi mogu biti najviše 9999,99")
        @Digits(integer = 4, fraction = 2, message = "Bodovi mogu imati najviše dvije decimale")
        BigDecimal points
) {}
