package com.example.app.score;

import java.math.BigDecimal;
import java.util.List;

/** Konačni poredak završenog kviza; places su poredani od prvog mjesta. */
public record StandingsResponse(Long quizId, String quizName, List<Place> places) {

    public record Place(int rank, String teamName, BigDecimal total) {}
}
