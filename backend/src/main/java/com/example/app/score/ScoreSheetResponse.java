package com.example.app.score;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Tablica bodova kviza: pitanja (stupci) i prijavljeni timovi (redovi) s bodovima i ukupnim zbrojem. */
public record ScoreSheetResponse(Long quizId, String quizName, String quizStatus,
                                 List<QuestionColumn> questions, List<TeamRow> teams) {

    public record QuestionColumn(Long id, Long position, String text) {}

    /** points: id pitanja → bodovi, samo za pitanja kojima su bodovi uneseni. */
    public record TeamRow(Long registrationId, String teamName, Map<Long, BigDecimal> points, BigDecimal total) {}
}
