package com.example.app.quiz;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "question")
public class Question {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id", nullable = false)
    private Quiz quiz;

    @Column(nullable = false)
    private String text;

    @Column(nullable = false)
    private Long points = 1L;

    /** Redni broj pitanja u kvizu, od 1. */
    @Column(nullable = false)
    private Long position;

    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<AnswerOption> options = new ArrayList<>();

    protected Question() {}

    /** Pitanje s ponuđenim odgovorima redom kako su zadani; točan je onaj s indeksom {@code correctIndex}. */
    public Question(Quiz quiz, String text, long position, List<String> answers, int correctIndex) {
        this.quiz = quiz;
        this.text = text;
        this.position = position;
        for (int i = 0; i < answers.size(); i++) {
            options.add(new AnswerOption(this, answers.get(i), (short) (i + 1), i == correctIndex));
        }
    }

    /** Postojećim odgovorima mijenja tekst redom; točan je onaj s indeksom {@code correctIndex}. */
    void edit(String text, List<String> answers, int correctIndex) {
        this.text = text;
        for (int i = 0; i < options.size(); i++) {
            options.get(i).edit(answers.get(i), i == correctIndex);
        }
    }

    /** Skida oznaku točnog odgovora sa svih odgovora (prvi korak promjene točnog odgovora). */
    void clearCorrect() {
        options.forEach(o -> o.edit(o.getText(), false));
    }

    void moveUp() { this.position--; }

    public Long getId() { return id; }
    public Quiz getQuiz() { return quiz; }
    public String getText() { return text; }
    public Long getPoints() { return points; }
    public Long getPosition() { return position; }
    public List<AnswerOption> getOptions() { return options; }
}
