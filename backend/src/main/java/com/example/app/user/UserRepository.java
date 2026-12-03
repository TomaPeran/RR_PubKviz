package com.example.app.user;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByUsernameIgnoreCase(String username);

    /** Korisnik zajedno s ulogom (uloga je inače LAZY), za prijavu. */
    @EntityGraph(attributePaths = "role")
    Optional<User> findWithRoleByEmailIgnoreCase(String email);

    /** Korisnik zajedno s ulogom, za provjeru tko je prijavljen u sesiji. */
    @EntityGraph(attributePaths = "role")
    Optional<User> findWithRoleById(Long id);

    /** Broj korisnika s danom ulogom, npr. countByRole_Name("Participant"). */
    long countByRole_Name(String roleName);
}
