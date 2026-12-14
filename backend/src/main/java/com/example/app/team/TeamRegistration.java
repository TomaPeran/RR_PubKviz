package com.example.app.team;

import com.example.app.quiz.Quiz;
import jakarta.persistence.*;

import java.time.OffsetDateTime;

/** Prijava tima na kviz (tablica team_registration). Par tim–kviz je jedinstven (uq_registration_team_quiz). */
@Entity
@Table(name = "team_registration")
public class TeamRegistration {

    public static final String ACTIVE = "active";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id", nullable = false)
    private Quiz quiz;

    @Column(name = "registered_at", nullable = false, updatable = false)
    private OffsetDateTime registeredAt = OffsetDateTime.now();

    @Column(nullable = false)
    private String status = ACTIVE;

    protected TeamRegistration() {}

    public TeamRegistration(Team team, Quiz quiz) {
        this.team = team;
        this.quiz = quiz;
    }

    public Long getId() { return id; }
    public Team getTeam() { return team; }
    public Quiz getQuiz() { return quiz; }
    public OffsetDateTime getRegisteredAt() { return registeredAt; }
    public String getStatus() { return status; }
}
