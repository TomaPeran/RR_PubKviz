package com.example.app.live;

import com.example.app.quiz.Question;
import com.example.app.team.TeamRegistration;
import jakarta.persistence.*;

import java.time.OffsetDateTime;

/** Odgovor tima na pitanje, poslan s mobitela (tablica team_answer). Par prijava–pitanje je jedinstven. */
@Entity
@Table(name = "team_answer")
public class TeamAnswer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registration_id", nullable = false)
    private TeamRegistration registration;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    /** Indeks (0–3) odabranog odgovora; null za pitanje s upisom. */
    private Short choice;

    /** Upisani odgovor; null za pitanje s ponuđenim odgovorima. */
    @Column(name = "text_answer")
    private String textAnswer;

    @Column(nullable = false)
    private boolean correct;

    @Column(name = "answered_at", nullable = false)
    private OffsetDateTime answeredAt = OffsetDateTime.now();

    protected TeamAnswer() {}

    public TeamAnswer(TeamRegistration registration, Question question) {
        this.registration = registration;
        this.question = question;
    }

    /** Novi ili promijenjeni odgovor (tim smije mijenjati odgovor dok točan nije otkriven). */
    void answer(Integer choice, String textAnswer, boolean correct) {
        this.choice = choice == null ? null : choice.shortValue();
        this.textAnswer = textAnswer;
        this.correct = correct;
        this.answeredAt = OffsetDateTime.now();
    }

    public Long getId() { return id; }
    public TeamRegistration getRegistration() { return registration; }
    public Question getQuestion() { return question; }
    public Integer getChoice() { return choice == null ? null : choice.intValue(); }
    public String getTextAnswer() { return textAnswer; }
    public boolean isCorrect() { return correct; }
}
