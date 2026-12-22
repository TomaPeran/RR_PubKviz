package com.example.app.quiz;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface QuestionRepository extends JpaRepository<Question, Long> {

    /** Pitanja kviza redom, zajedno s ponuđenim odgovorima i kategorijom. */
    @EntityGraph(attributePaths = {"options", "category"})
    List<Question> findByQuizIdOrderByPositionAsc(Long quizId);

    /** Pitanje s ponuđenim odgovorima i kategorijom (izvor za kopiranje u drugi kviz). */
    @EntityGraph(attributePaths = {"options", "category"})
    Optional<Question> findWithOptionsById(Long id);

    boolean existsByQuizIdAndTextIgnoreCase(Long quizId, String text);

    /** Pitanje samo ako pripada zadanom kvizu. */
    Optional<Question> findByIdAndQuizId(Long id, Long quizId);

    /** Najveći redni broj pitanja u kvizu, ili 0 ako kviz još nema pitanja. */
    @Query("select coalesce(max(q.position), 0) from Question q where q.quiz.id = :quizId")
    long maxPosition(@Param("quizId") Long quizId);

    /** Pitanje na zadanom rednom broju u kvizu, s odgovorima i kategorijom (trenutno pitanje na prezentaciji). */
    @EntityGraph(attributePaths = {"options", "category"})
    Optional<Question> findByQuizIdAndPosition(Long quizId, Long position);

    long countByQuizId(Long quizId);
}
