package com.example.app.rolerequest;

import java.time.OffsetDateTime;

/** Zahtjev za ulogu organizatora; {@code processedBy} je ime administratora koji je odlučio. */
public record RoleRequestResponse(Long id, Long userId, String userName, String userEmail, String userRole,
                                  String status, OffsetDateTime requestedAt,
                                  String processedBy, OffsetDateTime processedAt) {

    static RoleRequestResponse from(RoleRequest r) {
        return new RoleRequestResponse(r.getId(), r.getUser().getId(), r.getUser().getName(),
                r.getUser().getEmail(), r.getUser().getRole().getName(), r.getStatus(), r.getRequestedAt(),
                r.getProcessedBy() == null ? null : r.getProcessedBy().getName(), r.getProcessedAt());
    }
}
