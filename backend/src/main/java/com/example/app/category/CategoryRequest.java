package com.example.app.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @NotBlank(message = "Naziv kategorije je obavezan")
        @Size(max = 100, message = "Naziv kategorije može imati najviše 100 znakova")
        String name
) {}
