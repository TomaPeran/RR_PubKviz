package com.example.app.quiz;

import java.time.OffsetDateTime;

/** Kviz kakvog vidi frontend. */
public record QuizResponse(
        Long id,
        String name,
        String description,
        OffsetDateTime startsAt,
        String location,
        Long maxTeams,
        String status,
        Long organizerId,
        OffsetDateTime createdAt
) {
    static QuizResponse from(Quiz q) {
        return new QuizResponse(q.getId(), q.getName(), q.getDescription(), q.getStartsAt(),
                q.getLocation(), q.getMaxTeams(), q.getStatus(), q.getOrganizer().getId(), q.getCreatedAt());
    }
}
