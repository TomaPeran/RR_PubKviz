package com.example.app.score;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Rangiranje timova po ukupnim bodovima, od najviše prema najmanje.
 * Jednak zbroj dijeli mjesto, a sljedeće mjesto preskače toliko koliko je timova dijelilo (1, 1, 3).
 * Bodovi se uspoređuju po vrijednosti, pa su 4.5 i 4.50 jednaki.
 */
public final class Ranking {

    public record Ranked<T>(int rank, T item, BigDecimal total) {}

    private Ranking() {}

    /**
     * Rangira stavke po zbroju koji daje {@code total}. Kod jednakog zbroja zadržava ulazni redoslijed
     * (npr. po nazivu tima), jer je sortiranje stabilno.
     */
    public static <T> List<Ranked<T>> rank(List<T> items, Function<T, BigDecimal> total) {
        List<T> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparing(total).reversed());
        List<Ranked<T>> ranked = new ArrayList<>(sorted.size());
        for (int i = 0; i < sorted.size(); i++) {
            BigDecimal points = total.apply(sorted.get(i));
            boolean tied = i > 0 && points.compareTo(ranked.get(i - 1).total()) == 0;
            ranked.add(new Ranked<>(tied ? ranked.get(i - 1).rank() : i + 1, sorted.get(i), points));
        }
        return ranked;
    }
}
