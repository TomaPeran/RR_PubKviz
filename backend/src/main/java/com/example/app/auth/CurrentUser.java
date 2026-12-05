package com.example.app.auth;

import com.example.app.user.User;

/** Prijavljeni korisnik kakvog vidi frontend – nikad lozinka ni njezin hash. */
public record CurrentUser(Long id, String name, String username, String email, String role) {
    public static CurrentUser from(User u) {
    return new CurrentUser(
        u.getId(),
        u.getName(),
        u.getUsername(),
        u.getEmail(),
        u.getRole().getName()
    );
}
}
