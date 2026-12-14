package com.example.app.score;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Rangiranje timova: silazno po bodovima, jednak zbroj dijeli mjesto. */
class RankingTest {

    /** Rangira nazive timova po bodovima iz mape; ulazni redoslijed je onaj kod jednakog zbroja. */
    private static List<Ranking.Ranked<String>> rank(Map<String, String> points, String... teams) {
        return Ranking.rank(List.of(teams), t -> new BigDecimal(points.get(t)));
    }

    private static List<String> names(List<Ranking.Ranked<String>> ranked) {
        return ranked.stream().map(Ranking.Ranked::item).toList();
    }

    private static List<Integer> ranks(List<Ranking.Ranked<String>> ranked) {
        return ranked.stream().map(Ranking.Ranked::rank).toList();
    }

    @Test
    void teamsAreOrderedByTotalDescending() {
        var ranked = rank(Map.of("Alfa", "3", "Beta", "10", "Gama", "7.5"), "Alfa", "Beta", "Gama");

        assertEquals(List.of("Beta", "Gama", "Alfa"), names(ranked));
        assertEquals(List.of(1, 2, 3), ranks(ranked));
        assertEquals(new BigDecimal("10"), ranked.get(0).total());
    }

    @Test
    void equalTotalsShareRankAndNextRankSkips() {
        var ranked = rank(Map.of("Alfa", "5", "Beta", "8", "Gama", "8", "Delta", "2"), "Alfa", "Beta", "Delta", "Gama");

        assertEquals(List.of("Beta", "Gama", "Alfa", "Delta"), names(ranked));
        assertEquals(List.of(1, 1, 3, 4), ranks(ranked));
    }

    @Test
    void tieInTheMiddleAndAtTheBottom() {
        var ranked = rank(Map.of("A", "9", "B", "6", "C", "6", "D", "1", "E", "1"), "A", "B", "C", "D", "E");

        assertEquals(List.of(1, 2, 2, 4, 4), ranks(ranked));
    }

    @Test
    void allTeamsTiedShareFirstPlace() {
        var ranked = rank(Map.of("Alfa", "0", "Beta", "0", "Gama", "0"), "Alfa", "Beta", "Gama");

        assertEquals(List.of(1, 1, 1), ranks(ranked));
        assertEquals(List.of("Alfa", "Beta", "Gama"), names(ranked), "kod jednakog zbroja zadržava ulazni redoslijed");
    }

    @Test
    void decimalsAreComparedByValueNotScale() {
        var ranked = rank(Map.of("Alfa", "4.5", "Beta", "4.50", "Gama", "4.49"), "Alfa", "Beta", "Gama");

        assertEquals(List.of(1, 1, 3), ranks(ranked));
    }

    @Test
    void emptyListGivesEmptyRanking() {
        assertTrue(Ranking.rank(List.<String>of(), t -> BigDecimal.ZERO).isEmpty());
    }

    @Test
    void inputListIsNotModified() {
        List<String> teams = List.of("Alfa", "Beta");

        Ranking.rank(teams, t -> t.equals("Beta") ? BigDecimal.TEN : BigDecimal.ONE);

        assertEquals(List.of("Alfa", "Beta"), teams);
    }
}
