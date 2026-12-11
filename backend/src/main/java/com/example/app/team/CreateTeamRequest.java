package com.example.app.team;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateTeamRequest(
        @NotBlank(message = "Naziv tima je obavezan")
        @Size(max = 100, message = "Naziv tima može imati najviše 100 znakova")
        String name
) {}
