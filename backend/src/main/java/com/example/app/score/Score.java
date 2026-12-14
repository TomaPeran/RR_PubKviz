package com.example.app.score;

import com.example.app.quiz.Question;
import com.example.app.team.TeamRegistration;
import jakarta.persistence.*;

import java.math.BigDecimal;

/** Bodovi prijavljenog tima za jedno pitanje (tablica score). Par prijava–pitanje je jedinstven. */
@Entity
@Table(name = "score")
public class Score {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registration_id", nullable = false)
    private TeamRegistration registration;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal points;

    protected Score() {}

    public Score(TeamRegistration registration, Question question, BigDecimal points) {
        this.registration = registration;
        this.question = question;
        this.points = points;
    }

    void setPoints(BigDecimal points) { this.points = points; }

    public Long getId() { return id; }
    public TeamRegistration getRegistration() { return registration; }
    public Question getQuestion() { return question; }
    public BigDecimal getPoints() { return points; }
}
