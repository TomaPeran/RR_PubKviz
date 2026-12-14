package com.example.app.team;

import java.time.OffsetDateTime;
import java.util.List;

/** Prijavljeni timovi kviza za organizatora: „Prijavljeno registered / maksimalno maxTeams” i popis timova. */
public record RegisteredTeamsResponse(Long quizId, String quizName, String quizStatus,
                                      long registered, long maxTeams, List<RegisteredTeam> teams) {

    public record RegisteredTeam(Long teamId, String teamName, String leaderName, int memberCount,
                                 OffsetDateTime registeredAt) {

        static RegisteredTeam from(TeamRegistration r) {
            Team t = r.getTeam();
            return new RegisteredTeam(t.getId(), t.getName(), t.getLeader().getName(), t.getMembers().size(),
                    r.getRegisteredAt());
        }
    }
}
