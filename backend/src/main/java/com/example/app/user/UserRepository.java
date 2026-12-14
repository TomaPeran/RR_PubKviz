
package com.example.app.user;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByUsernameIgnoreCase(String username);
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);
    boolean existsByUsernameIgnoreCaseAndIdNot(String username, Long id);

    @EntityGraph(attributePaths = "role")
    Optional<User> findWithRoleByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = "role")
    Optional<User> findWithRoleById(Long id);

    @EntityGraph(attributePaths = "role")
    Optional<User> findWithRoleByUsernameIgnoreCase(String username);

    /** Broj korisnika s danom ulogom, npr. countByRole_Name("Participant"). */
    long countByRole_Name(String roleName);

    /** Svi korisnici s ulogom, po imenu – za administratorski pregled. */
    @EntityGraph(attributePaths = "role")
    List<User> findAllByOrderByNameAscIdAsc();
}
