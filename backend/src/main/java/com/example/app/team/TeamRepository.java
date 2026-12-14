package com.example.app.team;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TeamRepository extends JpaRepository<Team, Long> {

    /** Usporedba kao u indeksu uq_team_name_lower (V6), da provjera i baza jednako odlučuju. */
    @Query("select count(t) > 0 from Team t where lower(t.name) = lower(:name)")
    boolean existsByNameIgnoreCase(@Param("name") String name);

    /** Timovi u kojima je korisnik član (i oni koje vodi), po nazivu, zajedno s članovima. */
    @EntityGraph(attributePaths = {"leader", "members"})
    // Filtar je u podupitu da join za filtriranje ne suzi kolekciju članova koju učitava EntityGraph.
    @Query("select t from Team t where t.id in "
            + "(select t2.id from Team t2 join t2.members m where m.id = :userId) order by lower(t.name)")
    List<Team> findByMember(@Param("userId") Long userId);

    /** Timovi koje korisnik vodi, po nazivu. */
    @Query("select t from Team t where t.leader.id = :userId order by lower(t.name)")
    List<Team> findLedBy(@Param("userId") Long userId);
}
