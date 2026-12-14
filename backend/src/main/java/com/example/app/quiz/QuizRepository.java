package com.example.app.quiz;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface QuizRepository extends JpaRepository<Quiz, Long> {
    /** Kvizovi jednog organizatora, najbliži prvi. */
    List<Quiz> findByOrganizerIdOrderByStartsAtAsc(Long organizerId);

    /** Kviz zaključan do kraja transakcije, da dva istovremena dodavanja pitanja ne dobiju isti redni broj. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from Quiz q where q.id = :id")
    Optional<Quiz> findByIdForUpdate(@Param("id") Long id);

    /** Svim otvorenim kvizovima kojima je vrijeme početka prošlo postavlja status "finished". Vraća broj promijenjenih. */
    @Modifying
    @Query("update Quiz q set q.status = '" + Quiz.FINISHED + "' "
            + "where q.status = '" + Quiz.OPEN + "' and q.startsAt <= :now")
    int finishStarted(@Param("now") OffsetDateTime now);

    /** Nadolazeći kvizovi otvoreni za prijave (dakle ne otkazani ni završeni), najbliži prvi. */
    @EntityGraph(attributePaths = "organizer")
    List<Quiz> findByStatusAndStartsAtAfterOrderByStartsAtAsc(String status, OffsetDateTime now);

    /** Kviz zajedno s organizatorom (za stranicu s detaljima). */
    @EntityGraph(attributePaths = "organizer")
    Optional<Quiz> findWithOrganizerById(Long id);

    /**
     * Broj aktivnih prijava timova po kvizu: redovi [quizId, broj]. Kvizovi bez prijava nisu u rezultatu.
     * Nativni upit jer tablica team_registration još nema entitet (dolazi s prijavom tima na kviz, T-21).
     */
    @Query(value = "select quiz_id, count(*) from team_registration "
            + "where status = 'active' and quiz_id in (:ids) group by quiz_id", nativeQuery = true)
    List<Object[]> countActiveRegistrations(@Param("ids") Collection<Long> ids);

    /** Broj aktivnih prijava timova na jedan kviz (otkazane prijave se ne broje). */
    @Query(value = "select count(*) from team_registration where quiz_id = :id and status = 'active'",
            nativeQuery = true)
    long countActiveRegistrationsForQuiz(@Param("id") Long quizId);
}
