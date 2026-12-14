package com.example.app.team;

import com.example.app.quiz.Quiz;
import jakarta.persistence.*;

import java.time.OffsetDateTime;

/** Prijava tima na kviz (tablica team_registration). Par tim–kviz je jedinstven (uq_registration_team_quiz). */
@Entity
@Table(name = "team_registration")
public class TeamRegistration {

    public static final String ACTIVE = "active";
    public static final String CANCELLED = "cancelled";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id", nullable = false)
    private Quiz quiz;

    @Column(name = "registered_at", nullable = false)
    private OffsetDateTime registeredAt = OffsetDateTime.now();

    @Column(nullable = false)
    private String status = ACTIVE;

    protected TeamRegistration() {}

    public TeamRegistration(Team team, Quiz quiz) {
        this.team = team;
        this.quiz = quiz;
    }

    public boolean isActive() { return ACTIVE.equals(status); }

    /** Otkazana prijava ostaje u bazi (povijest), ali više ne zauzima mjesto na kvizu. */
    void cancel() { status = CANCELLED; }

    /**
     * Ponovna prijava nakon otkazivanja koristi isti redak, jer je par tim–kviz jedinstven
     * i za otkazane prijave. Vrijeme prijave postaje sadašnje, pa tim ide na kraj popisa.
     */
    void reactivate() {
        status = ACTIVE;
        registeredAt = OffsetDateTime.now();
    }

    public Long getId() { return id; }
    public Team getTeam() { return team; }
    public Quiz getQuiz() { return quiz; }
    public OffsetDateTime getRegisteredAt() { return registeredAt; }
    public String getStatus() { return status; }
}
