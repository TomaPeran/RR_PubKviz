package com.example.app.team;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TeamRegistrationRepository extends JpaRepository<TeamRegistration, Long> {

    /** Postoji li prijava tima na kviz u bilo kojem statusu (jedinstveni par tim–kviz u bazi). */
    boolean existsByTeamIdAndQuizId(Long teamId, Long quizId);

    /** Id-jevi timova koje korisnik vodi, a već su prijavljeni na kviz. */
    @Query("select r.team.id from TeamRegistration r where r.quiz.id = :quizId and r.team.leader.id = :userId")
    List<Long> findTeamIdsLedByUserForQuiz(@Param("quizId") Long quizId, @Param("userId") Long userId);
}
