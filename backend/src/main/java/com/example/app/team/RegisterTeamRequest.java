package com.example.app.team;

import jakarta.validation.constraints.NotNull;

public record RegisterTeamRequest(
        @NotNull(message = "Odaberi tim")
        Long teamId
) {}
