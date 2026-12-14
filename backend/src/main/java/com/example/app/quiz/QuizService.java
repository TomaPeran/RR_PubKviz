package com.example.app.quiz;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class QuizService {

    static final String NOT_FOUND = "Kviz ne postoji";
    static final String NOT_YOURS = "Možeš otkazati samo svoje kvizove";
    static final String ALREADY_CANCELLED = "Kviz je već otkazan";
    static final String NOT_CANCELLABLE = "Kviz se više ne može otkazati";
    static final String NOT_YOURS_EDIT = "Možeš uređivati samo svoje kvizove";
    static final String NOT_EDITABLE = "Kviz se više ne može uređivati jer je završen, otkazan ili je već počeo";
    static final String BELOW_REGISTERED = "Već je prijavljeno timova: %d. Maksimalan broj timova ne može biti manji od toga.";
    static final String NOT_YOURS_START = "Kviz može pokrenuti samo organizator koji ga je kreirao";
    static final String ALREADY_STARTED = "Kviz je već pokrenut";
    static final String START_EXPIRED = "Kviz se više ne može pokrenuti: rok je 30 minuta nakon zakazanog početka";
    static final String NO_QUESTIONS = "Kviz se ne može pokrenuti jer nema nijedno pitanje";
    static final String NO_TEAMS = "Kviz se ne može pokrenuti jer na njega nije prijavljen nijedan tim";
    static final String NOT_YOURS_FINISH = "Kviz može završiti samo organizator koji ga je kreirao";
    static final String NOT_STARTED = "Kviz još nije pokrenut";
    static final String ALREADY_FINISHED = "Kviz je već završen";
    static final String NOT_FINISHABLE = "Otkazan ili zatvoren kviz ne može se završiti";
    public static final String FULL ="Kviz je popunjen, prijava novih timova nije moguća";

    private final QuizRepository quizzes;
    private final UserRepository users;

    public QuizService(QuizRepository quizzes, UserRepository users) {
        this.quizzes = quizzes;
        this.users = users;
    }

    /** Sprema novi kviz povezan s prijavljenim organizatorom, sa statusom "Otvoren za prijave". */
    @Transactional
    public QuizResponse create(CreateQuizRequest request, CurrentUser organizer) {
        Quiz quiz = new Quiz(
                users.getReferenceById(organizer.id()),
                request.name().trim(),
                description(request),
                request.startsAt(),
                request.location().trim(),
                request.maxTeams());
        return QuizResponse.from(quizzes.save(quiz));
    }

    /** Kviz za formu za uređivanje; vidi ga samo organizator koji ga je kreirao. */
    @Transactional(readOnly = true)
    public QuizResponse get(Long quizId, CurrentUser organizer) {
        return QuizResponse.from(ownedQuiz(quizzes.findById(quizId), organizer, NOT_YOURS_EDIT));
    }

    /**
     * Mijenja podatke kviza. Smije samo organizator koji ga je kreirao, i samo dok je kviz otvoren
     * za prijave i nije počeo (dakle ne završen ni otkazan); inače 404 / 403 / 409.
     */
    @Transactional
    public QuizResponse update(Long quizId, CreateQuizRequest request, CurrentUser organizer) {
        Quiz quiz = ownedQuiz(quizzes.findByIdForUpdate(quizId), organizer, NOT_YOURS_EDIT);
        if (!quiz.isChangeable()) {
            throw error(HttpStatus.CONFLICT, NOT_EDITABLE);
        }
        // Kviz je zaključan (findByIdForUpdate), pa se broj prijava ne može promijeniti do kraja ove izmjene.
        long registered = quizzes.countActiveRegistrationsForQuiz(quizId);
        if (request.maxTeams() < registered) {
            throw new FieldErrorsException(HttpStatus.CONFLICT,
                    Map.of("maxTeams", BELOW_REGISTERED.formatted(registered)));
        }
        quiz.update(request.name().trim(), description(request), request.startsAt(),
                request.location().trim(), request.maxTeams());
        return QuizResponse.from(quiz);
    }

    /**
     * Provjera za prijavu tima na kviz (T-21): ako je kviz popunjen, baca 409 s porukom za frontend.
     * Kviz treba biti zaključan ({@link QuizRepository#findByIdForUpdate}) da dvije istovremene
     * prijave ne zauzmu isto zadnje mjesto.
     */
    public void requireFreeSpot(Quiz quiz) {
        if (quizzes.countActiveRegistrationsForQuiz(quiz.getId()) >= quiz.getMaxTeams()) {
            throw error(HttpStatus.CONFLICT, FULL);
        }
    }

    private static String description(CreateQuizRequest request) {
        return request.description() == null || request.description().isBlank()
                ? null
                : request.description().trim();
    }

    private static Quiz ownedQuiz(Optional<Quiz> found, CurrentUser organizer, String notYours) {
        Quiz quiz = found.orElseThrow(() -> error(HttpStatus.NOT_FOUND, NOT_FOUND));
        if (!quiz.getOrganizer().getId().equals(organizer.id())) {
            throw error(HttpStatus.FORBIDDEN, notYours);
        }
        return quiz;
    }

    /** Kvizovi koje je kreirao ovaj organizator. */
    @Transactional(readOnly = true)
    public List<QuizResponse> mine(CurrentUser organizer) {
        return quizzes.findByOrganizerIdOrderByStartsAtAsc(organizer.id()).stream()
                .map(QuizResponse::from)
                .toList();
    }

    /**
     * Otkazuje kviz. Smije ga otkazati samo organizator koji ga je kreirao, i to dok je
     * još otvoren za prijave (status "open"); inače 404 / 403 / 409 s porukom za frontend.
     */
    @Transactional
    public QuizResponse cancel(Long quizId, CurrentUser organizer) {
        // Zaključano do kraja transakcije, da istovremena izmjena kviza ne prepiše status "cancelled".
        Quiz quiz = ownedQuiz(quizzes.findByIdForUpdate(quizId), organizer, NOT_YOURS);
        if (Quiz.CANCELLED.equals(quiz.getStatus())) {
            throw error(HttpStatus.CONFLICT, ALREADY_CANCELLED);
        }
        if (!quiz.isChangeable()) {
            throw error(HttpStatus.CONFLICT, NOT_CANCELLABLE);
        }
        quiz.cancel(); // sprema se pri kraju transakcije
        return QuizResponse.from(quiz);
    }

    private static FieldErrorsException error(HttpStatus status, String message) {
        return new FieldErrorsException(status, Map.of("form", message));
    }

    /**
     * Pokreće kviz: status "in_progress", čime se zatvaraju i prijave timova. Smije samo organizator koji ga je
     * kreirao, dok je kviz otvoren i najkasnije {@link Quiz#START_GRACE} nakon zakazanog početka,
     * i samo ako kviz ima barem jedno pitanje i barem jedan prijavljeni tim; inače 404 / 403 / 409.
     */
    @Transactional
    public QuizResponse start(Long quizId, CurrentUser organizer) {
        // Zaključano kao i kod prijave tima, da se tim ne prijavi dok se kviz pokreće.
        Quiz quiz = ownedQuiz(quizzes.findByIdForUpdate(quizId), organizer, NOT_YOURS_START);
        if (Quiz.CANCELLED.equals(quiz.getStatus())) throw error(HttpStatus.CONFLICT, ALREADY_CANCELLED);
        if (Quiz.IN_PROGRESS.equals(quiz.getStatus())) throw error(HttpStatus.CONFLICT, ALREADY_STARTED);
        if (!quiz.isStartable()) throw error(HttpStatus.CONFLICT, START_EXPIRED);
        if (quizzes.countQuestions(quizId) == 0) throw error(HttpStatus.CONFLICT, NO_QUESTIONS);
        if (quizzes.countActiveRegistrationsForQuiz(quizId) == 0) throw error(HttpStatus.CONFLICT, NO_TEAMS);
        quiz.start();
        return QuizResponse.from(quiz);
    }

    /**
     * Završava kviz koji je u tijeku: status "finished", nakon čega se bodovi više ne mogu mijenjati.
     * Smije samo organizator koji ga je kreirao; inače 404 / 403 / 409.
     */
    @Transactional
    public QuizResponse finish(Long quizId, CurrentUser organizer) {
        // Zaključano, da se bodovi ne upišu u istom trenutku kad se kviz završava (ScoreService zaključava isto).
        Quiz quiz = ownedQuiz(quizzes.findByIdForUpdate(quizId), organizer, NOT_YOURS_FINISH);
        switch (quiz.getStatus()) {
            case Quiz.IN_PROGRESS -> quiz.finish();
            case Quiz.OPEN -> throw error(HttpStatus.CONFLICT, NOT_STARTED);
            case Quiz.FINISHED -> throw error(HttpStatus.CONFLICT, ALREADY_FINISHED);
            default -> throw error(HttpStatus.CONFLICT, NOT_FINISHABLE);
        }
        return QuizResponse.from(quiz);
    }

    /**
     * Kviz koji organizator ne pokrene do {@link Quiz#START_GRACE} nakon zakazanog početka prelazi u "closed".
     * Poziva ga {@link QuizStatusScheduler} svake minute. Vraća broj promijenjenih kvizova.
     */
    @Transactional
    public int closeUnstartedQuizzes() {
        return quizzes.closeNotStarted(OffsetDateTime.now().minus(Quiz.START_GRACE));
    }
}
