package com.example.app.quiz;

import jakarta.persistence.*;

/** Jedan od četiri ponuđena odgovora na pitanje. */
@Entity
@Table(name = "answer_option")
public class AnswerOption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(nullable = false)
    private String text;

    /** Redni broj odgovora (1–4). */
    @Column(nullable = false)
    private Short position;

    @Column(nullable = false)
    private boolean correct;

    protected AnswerOption() {}

    AnswerOption(Question question, String text, short position, boolean correct) {
        this.question = question;
        this.text = text;
        this.position = position;
        this.correct = correct;
    }

    void edit(String text, boolean correct) {
        this.text = text;
        this.correct = correct;
    }

    public Long getId() { return id; }
    public String getText() { return text; }
    public Short getPosition() { return position; }
    public boolean isCorrect() { return correct; }
}
