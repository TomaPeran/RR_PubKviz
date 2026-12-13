package com.example.app.quiz;

import com.example.app.category.Category;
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

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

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
    public Question(Quiz quiz, Category category, String text, long position, List<String> answers, int correctIndex) {
        this.quiz = quiz;
        this.category = category;
        this.text = text;
        this.position = position;
        for (int i = 0; i < answers.size(); i++) {
            options.add(new AnswerOption(this, answers.get(i), (short) (i + 1), i == correctIndex));
        }
    }

    /**
     * Mijenja tekst odgovora redom; točan je onaj s indeksom {@code correctIndex}. Odgovori koji nedostaju
     * se dodaju (pitanja upisana prije migracije V4 nemaju redaka u answer_option).
     */
    void edit(String text, Category category, List<String> answers, int correctIndex) {
        this.text = text;
        this.category = category;
        for (int i = 0; i < answers.size(); i++) {
            boolean correct = i == correctIndex;
            if (i < options.size()) options.get(i).edit(answers.get(i), correct);
            else options.add(new AnswerOption(this, answers.get(i), (short) (i + 1), correct));
        }
    }

    /** Skida oznaku točnog odgovora sa svih odgovora (prvi korak promjene točnog odgovora). */
    void clearCorrect() {
        options.forEach(o -> o.edit(o.getText(), false));
    }

    void moveUp() { this.position--; }

    public Long getId() { return id; }
    public Quiz getQuiz() { return quiz; }
    public Category getCategory() { return category; }
    public String getText() { return text; }
    public Long getPoints() { return points; }
    public Long getPosition() { return position; }
    public List<AnswerOption> getOptions() { return options; }
}
