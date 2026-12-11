package com.example.app.quiz;

import java.time.OffsetDateTime;

/**
 * Kviz kakvog vide sudionici: osnovni podaci, organizator i koliko je mjesta za timove još slobodno.
 * freeSpots = maxTeams − broj aktivnih prijava (nikad manje od 0); full je true kad slobodnih mjesta nema.
 */
public record AvailableQuizResponse(
        Long id,
        String name,
        String description,
        OffsetDateTime startsAt,
        String location,
        String status,
        String organizerName,
        long maxTeams,
        long registeredTeams,
        long freeSpots,
        boolean full
) {
    static AvailableQuizResponse from(Quiz q, long registeredTeams) {
        long free = Math.max(0, q.getMaxTeams() - registeredTeams);
        return new AvailableQuizResponse(q.getId(), q.getName(), q.getDescription(), q.getStartsAt(),
                q.getLocation(), q.getStatus(), q.getOrganizer().getName(),
                q.getMaxTeams(), registeredTeams, free, free == 0);
    }
}
