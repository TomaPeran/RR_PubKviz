package com.example.app.score;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ScoreRepository extends JpaRepository<Score, Long> {

    /** Svi uneseni bodovi na kvizu. */
    @Query("select s from Score s where s.registration.quiz.id = :quizId")
    List<Score> findByQuizId(@Param("quizId") Long quizId);

    List<Score> findByRegistrationId(Long registrationId);

    Optional<Score> findByRegistrationIdAndQuestionId(Long registrationId, Long questionId);
}
