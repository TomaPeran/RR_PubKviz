package com.example.app.team;

import com.example.app.user.User;

import java.util.Comparator;
import java.util.List;

/** Tim kakvog vidi frontend: voditelj je prvi u popisu članova, ostali po imenu. */
public record TeamResponse(Long id, String name, Long leaderId, List<Member> members) {

    public record Member(Long id, String name, String username) {
        static Member from(User u) { return new Member(u.getId(), u.getName(), u.getUsername()); }
    }

    static TeamResponse from(Team t) {
        Long leaderId = t.getLeader().getId();
        List<Member> members = t.getMembers().stream()
                .sorted(Comparator.comparing((User u) -> !u.getId().equals(leaderId))
                        .thenComparing(User::getName, String.CASE_INSENSITIVE_ORDER))
                .map(Member::from)
                .toList();
        return new TeamResponse(t.getId(), t.getName(), leaderId, members);
    }
}
