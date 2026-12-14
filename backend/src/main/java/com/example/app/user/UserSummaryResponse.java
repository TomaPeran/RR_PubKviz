package com.example.app.user;

import java.time.OffsetDateTime;

/** Redak administratorskog pregleda korisnika – bez lozinke i njezina hasha. */
public record UserSummaryResponse(Long id, String name, String username, String email, String role,
                                  boolean active, OffsetDateTime registeredAt) {

    public static UserSummaryResponse from(User u) {
        return new UserSummaryResponse(u.getId(), u.getName(), u.getUsername(), u.getEmail(),
                u.getRole().getName(), u.isActive(), u.getRegisteredAt());
    }
}
