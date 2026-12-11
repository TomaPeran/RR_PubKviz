package com.example.app.team;

import jakarta.validation.constraints.NotBlank;

/** Korisničko ime ili e-mail registriranog korisnika kojeg voditelj dodaje u tim. */
public record AddMemberRequest(
        @NotBlank(message = "Upiši korisničko ime ili e-mail")
        String login
) {}
