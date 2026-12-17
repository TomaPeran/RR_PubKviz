package com.example.app.quiz;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.category.Category;
import com.example.app.category.CategoryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class QuestionService {

    static final String NOT_YOURS = "Možeš uređivati samo svoje kvizove";
    static final String NOT_EDITABLE = "Pitanja se mogu mijenjati samo dok je kviz otvoren za prijave";
    static final String QUESTION_NOT_FOUND = "Pitanje ne postoji";
    static final String DUPLICATE_ANSWERS = "Ponuđeni odgovori moraju biti različiti";
    static final String UNKNOWN_CATEGORY = "Odabrana kategorija ne postoji";
    static final String ALREADY_IN_QUIZ = "Kviz već ima pitanje s istim tekstom";

    private final QuizRepository quizzes;
    private final QuestionRepository questions;
    private final CategoryRepository categories;

    public QuestionService(QuizRepository quizzes, QuestionRepository questions, CategoryRepository categories) {
        this.quizzes = quizzes;
        this.questions = questions;
        this.categories = categories;
    }

    /** Kviz i njegova pitanja redom. Vidi ih samo organizator koji je kreirao kviz. */
    @Transactional(readOnly = true)
    public QuizQuestionsResponse list(Long quizId, CurrentUser organizer) {
        Quiz quiz = ownedQuiz(quizzes.findById(quizId), organizer);
        List<QuestionResponse> list = questions.findByQuizIdOrderByPositionAsc(quizId).stream()
                .map(QuestionResponse::from)
                .toList();
        return new QuizQuestionsResponse(QuizResponse.from(quiz), list);
    }

    /**
     * Dodaje pitanje na kraj kviza. Kviz mora pripadati organizatoru i biti otvoren za prijave;
     * inače 404 / 403 / 409 s porukom za frontend.
     */
    @Transactional
    public QuestionResponse add(Long quizId, QuestionRequest request, CurrentUser organizer) {
        Quiz quiz = editableQuiz(quizId, organizer);
        Category category = category(request);
        long position = questions.maxPosition(quizId) + 1;
        String text = request.text().trim();
        Question question = request.isText()
                ? new Question(quiz, category, text, position, request.textAnswer().strip())
                : new Question(quiz, category, text, position, trimmedAnswers(request), request.correctAnswer());
        question.changeDifficulty(request.difficulty());
        return QuestionResponse.from(questions.save(question));
    }

    /**
     * Kopira pitanje (tekst, kategoriju, tip i odgovore) na kraj organizatorova kviza. Ista pravila kao
     * {@link #add}; 404 ako izvorno pitanje ne postoji, 409 ako kviz već ima pitanje s istim tekstom.
     */
    @Transactional
    public QuestionResponse copy(Long quizId, Long sourceId, CurrentUser organizer) {
        Quiz quiz = editableQuiz(quizId, organizer);
        Question source = questions.findWithOptionsById(sourceId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "form", QUESTION_NOT_FOUND));
        if (questions.existsByQuizIdAndTextIgnoreCase(quizId, source.getText())) {
            throw error(HttpStatus.CONFLICT, "form", ALREADY_IN_QUIZ);
        }
        long position = questions.maxPosition(quizId) + 1;
        return QuestionResponse.from(questions.save(source.copyTo(quiz, position)));
    }

    /**
     * Mijenja tekst pitanja, odgovore, točan odgovor i težinu; pitanje može promijeniti i tip.
     * Ista pravila kao {@link #add}, plus 404 za nepostojeće pitanje.
     */
    @Transactional
    public QuestionResponse update(Long quizId, Long questionId, QuestionRequest request, CurrentUser organizer) {
        editableQuiz(quizId, organizer);
        Category category = category(request);
        Question question = questionOf(quizId, questionId);
        question.changeDifficulty(request.difficulty());
        if (request.isText()) {
            question.editText(request.text().trim(), category, request.textAnswer().strip());
            return QuestionResponse.from(question);
        }
        List<String> answers = trimmedAnswers(request);
        // Baza dopušta najviše jedan točan odgovor po pitanju i provjerava to nakon svakog retka,
        // pa se stara oznaka mora spremiti prije nove.
        question.clearCorrect();
        questions.flush();
        question.edit(request.text().trim(), category, answers, request.correctAnswer());
        return QuestionResponse.from(question);
    }

    /** Briše pitanje; pitanja iza njega pomiču se za jedno mjesto naprijed da redni brojevi ostanu bez rupa. */
    @Transactional
    public void delete(Long quizId, Long questionId, CurrentUser organizer) {
        editableQuiz(quizId, organizer);
        Question question = questionOf(quizId, questionId);
        questions.delete(question);
        questions.findByQuizIdOrderByPositionAsc(quizId).stream()
                .filter(q -> q.getPosition() > question.getPosition())
                .forEach(Question::moveUp);
    }

    /** Kviz zaključan do kraja transakcije; mora pripadati organizatoru i biti otvoren za prijave (inače 404 / 403 / 409). */
    private Quiz editableQuiz(Long quizId, CurrentUser organizer) {
        Quiz quiz = ownedQuiz(quizzes.findByIdForUpdate(quizId), organizer);
        if (!quiz.isChangeable()) {
            throw error(HttpStatus.CONFLICT, "form", NOT_EDITABLE);
        }
        return quiz;
    }

    private Question questionOf(Long quizId, Long questionId) {
        return questions.findByIdAndQuizId(questionId, quizId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "form", QUESTION_NOT_FOUND));
    }

    private Category category(QuestionRequest request) {
        return categories.findById(request.categoryId())
                .orElseThrow(() -> error(HttpStatus.BAD_REQUEST, "categoryId", UNKNOWN_CATEGORY));
    }

    private static List<String> trimmedAnswers(QuestionRequest request) {
        List<String> answers = request.answers().stream().map(String::trim).toList();
        if (hasDuplicates(answers)) {
            throw error(HttpStatus.BAD_REQUEST, "answers", DUPLICATE_ANSWERS);
        }
        return answers;
    }

    private static Quiz ownedQuiz(Optional<Quiz> found, CurrentUser organizer) {
        Quiz quiz = found.orElseThrow(() -> error(HttpStatus.NOT_FOUND, "form", QuizService.NOT_FOUND));
        if (!quiz.getOrganizer().getId().equals(organizer.id())) {
            throw error(HttpStatus.FORBIDDEN, "form", NOT_YOURS);
        }
        return quiz;
    }

    private static boolean hasDuplicates(List<String> answers) {
        Set<String> seen = new HashSet<>();
        return !answers.stream().allMatch(a -> seen.add(a.toLowerCase(Locale.ROOT)));
    }

    private static FieldErrorsException error(HttpStatus status, String field, String message) {
        return new FieldErrorsException(status, Map.of(field, message));
    }
}
