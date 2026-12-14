package com.example.app.team;

import java.time.OffsetDateTime;

/** Završeni kviz na kojem je sudjelovao korisnikov tim; poredak se dohvaća posebno, po quizId. */
public record TeamResultResponse(Long quizId, String quizName, OffsetDateTime startsAt, String location,
                                 Long teamId, String teamName) {

    static TeamResultResponse from(TeamRegistration r) {
        return new TeamResultResponse(r.getQuiz().getId(), r.getQuiz().getName(), r.getQuiz().getStartsAt(),
                r.getQuiz().getLocation(), r.getTeam().getId(), r.getTeam().getName());
    }
}
