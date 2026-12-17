package com.example.app.quiz;

import com.example.app.category.Category;
import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "question")
public class Question {

    /** Četiri ponuđena odgovora, jedan točan. */
    public static final String CHOICE = "choice";
    /** Natjecatelj sam upisuje odgovor; točan je u {@code textAnswer}. */
    public static final String TEXT = "text";

    /** Težine pitanja (osnovna škola, srednja škola, fakultet), iste kao u CHECK uvjetu migracije V10. */
    public static final String ELEMENTARY = "elementary";
    public static final String HIGH_SCHOOL = "high_school";
    public static final String UNIVERSITY = "university";
    static final Set<String> DIFFICULTIES = Set.of(ELEMENTARY, HIGH_SCHOOL, UNIVERSITY);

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

    @Column(nullable = false)
    private String type = CHOICE;

    /** Točan odgovor pitanja s upisom; null za pitanje s ponuđenim odgovorima. */
    @Column(name = "text_answer")
    private String textAnswer;

    /** Jedna od {@link #DIFFICULTIES}; null za pitanja kojima težina nije odabrana (npr. starija od V10). */
    private String difficulty;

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

    /** Pitanje s upisom odgovora; natjecatelji vide samo masku točnog odgovora. */
    public Question(Quiz quiz, Category category, String text, long position, String textAnswer) {
        this.quiz = quiz;
        this.category = category;
        this.text = text;
        this.position = position;
        this.type = TEXT;
        this.textAnswer = textAnswer;
    }

    /**
     * Mijenja tekst odgovora redom; točan je onaj s indeksom {@code correctIndex}. Odgovori koji nedostaju
     * se dodaju (pitanja upisana prije migracije V4 i pitanja koja su bila s upisom nemaju redaka u answer_option).
     */
    void edit(String text, Category category, List<String> answers, int correctIndex) {
        this.text = text;
        this.category = category;
        this.type = CHOICE;
        this.textAnswer = null;
        for (int i = 0; i < answers.size(); i++) {
            boolean correct = i == correctIndex;
            if (i < options.size()) options.get(i).edit(answers.get(i), correct);
            else options.add(new AnswerOption(this, answers.get(i), (short) (i + 1), correct));
        }
    }

    /** Pretvara pitanje u pitanje s upisom odgovora; ponuđeni odgovori se brišu. */
    void editText(String text, Category category, String textAnswer) {
        this.text = text;
        this.category = category;
        this.type = TEXT;
        this.textAnswer = textAnswer;
        options.clear();
    }

    void changeDifficulty(String difficulty) {
        this.difficulty = difficulty;
    }

    /** Novo pitanje s istim tekstom, kategorijom, tipom, težinom i odgovorima, na danom mjestu u drugom kvizu. */
    Question copyTo(Quiz target, long position) {
        Question copy = isText()
                ? new Question(target, category, text, position, textAnswer)
                : new Question(target, category, text, position,
                        options.stream().map(AnswerOption::getText).toList(), correctIndex());
        copy.difficulty = difficulty;
        return copy;
    }

    private int correctIndex() {
        int correct = 0;
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).isCorrect()) correct = i;
        }
        return correct;
    }

    public boolean isText() { return TEXT.equals(type); }

    /** Je li upisani odgovor točan (vidi {@link TextAnswers#matches}); za pitanje s ponuđenim odgovorima uvijek false. */
    public boolean isCorrectText(String given) {
        return isText() && TextAnswers.matches(given, textAnswer);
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
    public String getType() { return type; }
    public String getTextAnswer() { return textAnswer; }
    public String getDifficulty() { return difficulty; }
}
