package com.example.app.quiz;

import java.time.OffsetDateTime;

/** Redak administratorskog pregleda kvizova. */
public record AdminQuizResponse(Long id, String name, String organizerName, String organizerEmail,
                                OffsetDateTime startsAt, String location, String status) {

    static AdminQuizResponse from(Quiz q) {
        return new AdminQuizResponse(q.getId(), q.getName(), q.getOrganizer().getName(),
                q.getOrganizer().getEmail(), q.getStartsAt(), q.getLocation(), q.getStatus());
    }
}
