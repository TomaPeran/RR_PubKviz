package com.example.app.quiz;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

/**
 * Podaci s forme za novi kviz. Datum i vrijeme frontend spaja u jedan trenutak
 * s vremenskom zonom preglednika, npr. "2026-12-18T20:00:00+01:00".
 */
public record CreateQuizRequest(
        @NotBlank(message = "Naziv je obavezan")
        @Size(max = 200, message = "Naziv može imati najviše 200 znakova")
        String name,

        @Size(max = 2000, message = "Opis može imati najviše 2000 znakova")
        String description,

        @NotNull(message = "Datum i vrijeme su obavezni")
        @Future(message = "Datum i vrijeme ne mogu biti u prošlosti")
        OffsetDateTime startsAt,

        @NotBlank(message = "Lokacija je obavezna")
        @Size(max = 255, message = "Lokacija može imati najviše 255 znakova")
        String location,

        @NotNull(message = "Maksimalan broj timova je obavezan")
        @Min(value = 1, message = "Maksimalan broj timova mora biti barem 1")
        @Max(value = 500, message = "Maksimalan broj timova može biti najviše 500")
        Long maxTeams
) {}
