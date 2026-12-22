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

    /**
     * Otvorenim kvizovima koji nisu pokrenuti, a zakazani početak im je prije :deadline, postavlja status "closed".
     * Vraća broj promijenjenih. Kviz koji se upravo pokreće drži zaključan redak, pa ga ovaj upit nakon toga preskoči.
     */
    @Modifying
    @Query("update Quiz q set q.status = '" + Quiz.CLOSED + "' "
            + "where q.status = '" + Quiz.OPEN + "' and q.startsAt < :deadline")
    int closeNotStarted(@Param("deadline") OffsetDateTime deadline);

    /** Broj pitanja kviza. */
    @Query("select count(q) from Question q where q.quiz.id = :quizId")
    long countQuestions(@Param("quizId") Long quizId);

    /** Nadolazeći kvizovi otvoreni za prijave (dakle ne otkazani ni završeni), najbliži prvi. */
    @EntityGraph(attributePaths = "organizer")
    List<Quiz> findByStatusAndStartsAtAfterOrderByStartsAtAsc(String status, OffsetDateTime now);

    /** Svi kvizovi s organizatorom, najnoviji prvi (administratorski pregled). */
    @EntityGraph(attributePaths = "organizer")
    List<Quiz> findAllByOrderByStartsAtDescIdDesc();

    /** Kvizovi u danom statusu s organizatorom, najnoviji prvi (administratorski pregled s filtrom). */
    @EntityGraph(attributePaths = "organizer")
    List<Quiz> findByStatusOrderByStartsAtDescIdDesc(String status);

    /** Kviz zajedno s organizatorom (za stranicu s detaljima). */
    @EntityGraph(attributePaths = "organizer")
    Optional<Quiz> findWithOrganizerById(Long id);

    /**
     * Broj aktivnih prijava timova po kvizu: redovi [quizId, broj]. Kvizovi bez prijava nisu u rezultatu.
     * Nativni upit da paket quiz ne ovisi o entitetu TeamRegistration iz paketa team.
     */
    @Query(value = "select quiz_id, count(*) from team_registration "
            + "where status = 'active' and quiz_id in (:ids) group by quiz_id", nativeQuery = true)
    List<Object[]> countActiveRegistrations(@Param("ids") Collection<Long> ids);

    /** Broj aktivnih prijava timova na jedan kviz (otkazane prijave se ne broje). */
    @Query(value = "select count(*) from team_registration where quiz_id = :id and status = 'active'",
            nativeQuery = true)
    long countActiveRegistrationsForQuiz(@Param("id") Long quizId);

    /** Kviz po kodu za pridruživanje (iz QR koda). */
    Optional<Quiz> findByJoinCode(String joinCode);
}
