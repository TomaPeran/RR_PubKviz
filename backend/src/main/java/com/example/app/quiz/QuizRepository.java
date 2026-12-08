package com.example.app.quiz;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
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
}
