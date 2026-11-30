package com.example.app.auth;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "E-mail je obavezan")
        String email,

        @NotBlank(message = "Lozinka je obavezna")
        String password
) {}
