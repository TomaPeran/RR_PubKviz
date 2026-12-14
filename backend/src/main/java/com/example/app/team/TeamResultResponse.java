package com.example.app.team;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Završeni kviz na kojem je sudjelovao korisnikov tim, s osvojenim mjestom i ukupnim bodovima tima. */
public record TeamResultResponse(Long quizId, String quizName, OffsetDateTime startsAt, String location,
                                 Long teamId, String teamName, int rank, BigDecimal total) {

    static TeamResultResponse from(TeamRegistration r, int rank, BigDecimal total) {
        return new TeamResultResponse(r.getQuiz().getId(), r.getQuiz().getName(), r.getQuiz().getStartsAt(),
                r.getQuiz().getLocation(), r.getTeam().getId(), r.getTeam().getName(), rank, total);
    }
}
