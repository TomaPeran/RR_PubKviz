package com.example.app.live;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TeamAnswerRepository extends JpaRepository<TeamAnswer, Long> {

    Optional<TeamAnswer> findByRegistrationIdAndQuestionId(Long registrationId, Long questionId);

    /** Svi odgovori na pitanje, s prijavom (za automatske bodove). */
    @EntityGraph(attributePaths = "registration")
    List<TeamAnswer> findByQuestionId(Long questionId);

    long countByQuestionId(Long questionId);
}
