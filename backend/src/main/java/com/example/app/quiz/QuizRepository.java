package com.example.app.quiz;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuizRepository extends JpaRepository<Quiz, Long> {
    /** Kvizovi jednog organizatora, najbliži prvi. */
    List<Quiz> findByOrganizerIdOrderByStartsAtAsc(Long organizerId);
}
