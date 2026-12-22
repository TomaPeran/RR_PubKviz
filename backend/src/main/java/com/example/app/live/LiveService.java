package com.example.app.live;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.live.LiveDtos.*;
import com.example.app.quiz.AnswerOption;
import com.example.app.quiz.Question;
import com.example.app.quiz.QuestionRepository;
import com.example.app.quiz.Quiz;
import com.example.app.quiz.QuizRepository;
import com.example.app.quiz.QuizService;
import com.example.app.quiz.TextAnswers;
import com.example.app.score.ScoreService;
import com.example.app.team.Team;
import com.example.app.team.TeamRegistration;
import com.example.app.team.TeamRegistrationRepository;
import com.example.app.team.TeamRepository;
import com.example.app.user.Role;
import com.example.app.user.RoleRepository;
import com.example.app.user.User;
import com.example.app.user.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Igranje kviza s mobitela. Organizator prikaže QR kod; voditelj tima ga skenira, upiše naziv tima i
 * pridruži se bez registracije (stvara se gostujući račun, tim i prijava na kviz). Tijekom kviza mobitel
 * prikazuje pitanje koje je organizator stavio na prezentaciju, a tim šalje odgovor. Kad organizator
 * otkrije točan odgovor, timovi koji su odgovorili dobiju bodove u tablicu bodova.
 */
@Service
public class LiveService {

    static final String NOT_FOUND = "Kviz ne postoji";
    static final String BAD_CODE = "Kod za pridruživanje nije ispravan";
    static final String NOT_YOURS = "Ovo može samo organizator koji je kreirao kviz";
    static final String NOT_JOINABLE = "Pridruživanje više nije moguće: kviz je već počeo ili je zatvoren";
    static final String TEAM_TAKEN = "Tim s tim nazivom već postoji, odaberi drugi naziv";
    static final String NOT_IN_QUIZ = "Nisi voditelj tima prijavljenog na ovaj kviz";
    static final String NOT_RUNNING = "Kviz trenutno nije u tijeku";
    static final String NOT_CURRENT = "Ovo pitanje više nije aktivno";
    static final String ALREADY_REVEALED = "Točan odgovor je već otkriven, odgovor se više ne može mijenjati";
    static final String CHOOSE = "Odaberi jedan od ponuđenih odgovora";
    static final String TYPE_ANSWER = "Upiši odgovor";
    static final String NO_SUCH_QUESTION = "Pitanje ne postoji";

    /** Bez slova i znamenki koje se lako zamijene (0/O, 1/I/L). */
    private static final String CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final QuizRepository quizzes;
    private final QuestionRepository questions;
    private final TeamRepository teams;
    private final TeamRegistrationRepository registrations;
    private final TeamAnswerRepository answers;
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;
    private final QuizService quizService;
    private final ScoreService scoreService;

    public LiveService(QuizRepository quizzes, QuestionRepository questions, TeamRepository teams,
                       TeamRegistrationRepository registrations, TeamAnswerRepository answers,
                       UserRepository users, RoleRepository roles, PasswordEncoder passwordEncoder,
                       QuizService quizService, ScoreService scoreService) {
        this.quizzes = quizzes;
        this.questions = questions;
        this.teams = teams;
        this.registrations = registrations;
        this.answers = answers;
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
        this.quizService = quizService;
        this.scoreService = scoreService;
    }

    // ---------------------------------------------------------------- QR kod i pridruživanje

    /** Organizator: kod za QR (stvara se pri prvom pozivu i ostaje isti). */
    @Transactional
    public JoinCodeResponse joinCode(Long quizId, CurrentUser organizer) {
        Quiz quiz = ownedQuiz(quizzes.findByIdForUpdate(quizId), organizer);
        if (quiz.getJoinCode() == null) {
            String code;
            do { code = newCode(); } while (quizzes.findByJoinCode(code).isPresent());
            quiz.assignJoinCode(code);
        }
        return new JoinCodeResponse(quiz.getId(), quiz.getName(), quiz.getJoinCode(), quiz.getStatus(),
                quiz.isJoinable(), quizzes.countActiveRegistrationsForQuiz(quiz.getId()), quiz.getMaxTeams());
    }

    /** Javna stranica za pridruživanje: o kojem je kvizu riječ, može li se pridružiti i je li ovaj preglednik već u kvizu. */
    @Transactional(readOnly = true)
    public JoinInfoResponse joinInfo(String code, Optional<Long> sessionUserId) {
        Quiz quiz = quizByCode(code);
        long free = Math.max(0, quiz.getMaxTeams() - quizzes.countActiveRegistrationsForQuiz(quiz.getId()));
        String joined = sessionUserId.flatMap(id -> ledRegistration(quiz.getId(), id))
                .map(r -> r.getTeam().getName()).orElse(null);
        String reason = !quiz.isJoinable() ? NOT_JOINABLE : free == 0 ? QuizService.FULL : null;
        return new JoinInfoResponse(quiz.getId(), quiz.getName(), quiz.getStartsAt(), quiz.getLocation(),
                reason == null, reason, free, joined);
    }

    /**
     * Pridruživanje QR kodom: stvara gostujući račun (sudionik bez lozinke koju itko zna), tim s tim
     * voditeljem i prijavu na kviz. Vraća id gostujućeg korisnika, kojeg controller prijavi u sesiju.
     * Ako je ovaj preglednik već voditelj prijavljenog tima, samo ga vraća (npr. ponovno skeniranje).
     */
    @Transactional
    public Joined join(String code, JoinRequest request, Optional<Long> sessionUserId) {
        Quiz quiz = quizzes.findByJoinCode(normalize(code))
                .flatMap(q -> quizzes.findByIdForUpdate(q.getId()))
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "form", BAD_CODE));
        Optional<TeamRegistration> already = sessionUserId.flatMap(id -> ledRegistration(quiz.getId(), id));
        if (already.isPresent()) {
            return new Joined(sessionUserId.get(),
                    new JoinResponse(quiz.getId(), quiz.getName(), already.get().getTeam().getName()));
        }
        if (!quiz.isJoinable()) throw error(HttpStatus.CONFLICT, "form", NOT_JOINABLE);
        quizService.requireFreeSpot(quiz);

        String teamName = request.teamName().trim();
        if (teams.existsByNameIgnoreCase(teamName)) throw error(HttpStatus.CONFLICT, "teamName", TEAM_TAKEN);
        Role participant = roles.findByName(Role.PARTICIPANT)
                .orElseThrow(() -> new IllegalStateException("Uloga Participant ne postoji"));
        String username = "gost-" + UUID.randomUUID().toString().substring(0, 8);
        User guest = users.save(new User(teamName, username, username + "@gost.pubkviz.local",
                passwordEncoder.encode(UUID.randomUUID().toString()), participant));
        try {
            Team team = teams.saveAndFlush(new Team(teamName, guest));
            registrations.saveAndFlush(new TeamRegistration(team, quiz));
        } catch (DataIntegrityViolationException e) {
            // Isti naziv tima spremljen u međuvremenu s drugog mobitela (uq_team_name_lower).
            throw error(HttpStatus.CONFLICT, "teamName", TEAM_TAKEN);
        }
        return new Joined(guest.getId(), new JoinResponse(quiz.getId(), quiz.getName(), teamName));
    }

    /** Rezultat pridruživanja: koga prijaviti u sesiju i što vratiti mobitelu. */
    public record Joined(Long userId, JoinResponse response) {}

    // ---------------------------------------------------------------- mobitel tima

    /** Stanje za mobitel voditelja tima: trenutno pitanje i odgovor tima (točan tek nakon otkrivanja). */
    @Transactional(readOnly = true)
    public LiveStateResponse state(Long quizId, CurrentUser user) {
        Quiz quiz = quizzes.findById(quizId).orElseThrow(() -> error(HttpStatus.NOT_FOUND, "form", NOT_FOUND));
        TeamRegistration registration = ledRegistration(quizId, user.id())
                .orElseThrow(() -> error(HttpStatus.FORBIDDEN, "form", NOT_IN_QUIZ));
        int total = (int) questions.countByQuizId(quizId);
        LiveStateResponse.Current current = null;
        if (Quiz.IN_PROGRESS.equals(quiz.getStatus()) && quiz.getCurrentPosition() != null) {
            current = questions.findByQuizIdAndPosition(quizId, quiz.getCurrentPosition())
                    .map(q -> current(q, quiz.isAnswerRevealed(),
                            answers.findByRegistrationIdAndQuestionId(registration.getId(), q.getId())))
                    .orElse(null);
        }
        return new LiveStateResponse(quiz.getId(), quiz.getName(), quiz.getStatus(),
                registration.getTeam().getName(), total, current);
    }

    /** Odgovor tima na trenutno pitanje; smije se mijenjati dok organizator ne otkrije točan odgovor. */
    @Transactional
    public LiveStateResponse answer(Long quizId, AnswerRequest request, CurrentUser user) {
        Quiz quiz = quizzes.findById(quizId).orElseThrow(() -> error(HttpStatus.NOT_FOUND, "form", NOT_FOUND));
        TeamRegistration registration = ledRegistration(quizId, user.id())
                .orElseThrow(() -> error(HttpStatus.FORBIDDEN, "form", NOT_IN_QUIZ));
        if (!Quiz.IN_PROGRESS.equals(quiz.getStatus())) throw error(HttpStatus.CONFLICT, "form", NOT_RUNNING);
        Question question = questions.findByIdAndQuizId(request.questionId(), quizId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "form", NO_SUCH_QUESTION));
        if (!question.getPosition().equals(quiz.getCurrentPosition())) {
            throw error(HttpStatus.CONFLICT, "form", NOT_CURRENT);
        }
        if (quiz.isAnswerRevealed()) throw error(HttpStatus.CONFLICT, "form", ALREADY_REVEALED);

        Integer choice = null;
        String text = null;
        boolean correct;
        if (question.isText()) {
            text = request.text() == null ? "" : request.text().trim();
            if (text.isEmpty()) throw error(HttpStatus.BAD_REQUEST, "text", TYPE_ANSWER);
            correct = question.isCorrectText(text);
        } else {
            choice = request.choice();
            List<AnswerOption> options = question.getOptions();
            if (choice == null || choice < 0 || choice >= options.size()) {
                throw error(HttpStatus.BAD_REQUEST, "choice", CHOOSE);
            }
            correct = options.get(choice).isCorrect();
        }

        TeamAnswer answer = answers.findByRegistrationIdAndQuestionId(registration.getId(), question.getId())
                .orElseGet(() -> new TeamAnswer(registration, question));
        answer.answer(choice, text, correct);
        try {
            answers.saveAndFlush(answer);
        } catch (DataIntegrityViolationException e) {
            // Dva istovremena slanja s istog mobitela: drugi zahtjev ažurira već spremljeni odgovor.
            TeamAnswer existing = answers.findByRegistrationIdAndQuestionId(registration.getId(), question.getId())
                    .orElseThrow(() -> e);
            existing.answer(choice, text, correct);
        }
        return state(quizId, user);
    }

    // ---------------------------------------------------------------- organizator (prezentacija)

    /**
     * Prezentacija javlja koje je pitanje na ekranu i je li odgovor otkriven. Kad se odgovor otkrije,
     * timovi koji su odgovorili dobiju bodove (bodovi pitanja za točan odgovor, inače 0).
     */
    @Transactional
    public LiveStatsResponse present(Long quizId, PresentRequest request, CurrentUser organizer) {
        Quiz quiz = ownedQuiz(quizzes.findByIdForUpdate(quizId), organizer);
        if (!Quiz.IN_PROGRESS.equals(quiz.getStatus())) throw error(HttpStatus.CONFLICT, "form", NOT_RUNNING);
        Question question = questions.findByQuizIdAndPosition(quizId, request.position())
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "form", NO_SUCH_QUESTION));
        quiz.showQuestion(request.position(), request.revealed());
        if (request.revealed()) {
            BigDecimal points = BigDecimal.valueOf(question.getPoints());
            for (TeamAnswer answer : answers.findByQuestionId(question.getId())) {
                if (answer.getRegistration().isActive()) {
                    scoreService.recordAutomatic(answer.getRegistration(), question,
                            answer.isCorrect() ? points : BigDecimal.ZERO);
                }
            }
        }
        return stats(quiz, question);
    }

    /** Koliko je timova odgovorilo na pitanje koje je trenutno na prezentaciji. */
    @Transactional(readOnly = true)
    public LiveStatsResponse stats(Long quizId, CurrentUser organizer) {
        Quiz quiz = ownedQuiz(quizzes.findById(quizId), organizer);
        Question question = quiz.getCurrentPosition() == null ? null
                : questions.findByQuizIdAndPosition(quizId, quiz.getCurrentPosition()).orElse(null);
        return stats(quiz, question);
    }

    private LiveStatsResponse stats(Quiz quiz, Question question) {
        long teamsInQuiz = quizzes.countActiveRegistrationsForQuiz(quiz.getId());
        long answered = question == null ? 0 : answers.countByQuestionId(question.getId());
        return new LiveStatsResponse(quiz.getCurrentPosition(), quiz.isAnswerRevealed(), answered, teamsInQuiz);
    }

    // ---------------------------------------------------------------- pomoćno

    private static LiveStateResponse.Current current(Question q, boolean revealed, Optional<TeamAnswer> mine) {
        Integer correctChoice = null;
        List<String> options = null;
        String mask = null;
        if (q.isText()) {
            mask = TextAnswers.mask(q.getTextAnswer());
        } else {
            options = q.getOptions().stream().map(AnswerOption::getText).toList();
            for (int i = 0; i < q.getOptions().size(); i++) if (q.getOptions().get(i).isCorrect()) correctChoice = i;
        }
        return new LiveStateResponse.Current(q.getId(), q.getPosition(), q.getText(), q.getType(),
                q.getCategory().getName(), options, mask, revealed,
                mine.map(TeamAnswer::getChoice).orElse(null),
                mine.map(TeamAnswer::getTextAnswer).orElse(null),
                revealed ? mine.map(TeamAnswer::isCorrect).orElse(null) : null,
                revealed && !q.isText() ? correctChoice : null,
                revealed && q.isText() ? q.getTextAnswer() : null);
    }

    /** Aktivna prijava tima kojem je korisnik voditelj, na zadani kviz. */
    private Optional<TeamRegistration> ledRegistration(Long quizId, Long userId) {
        return registrations.findTeamIdsLedByUserForQuiz(quizId, userId).stream().findFirst()
                .flatMap(teamId -> registrations.findByTeamIdAndQuizId(teamId, quizId));
    }

    private Quiz quizByCode(String code) {
        return quizzes.findByJoinCode(normalize(code))
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "form", BAD_CODE));
    }

    private static String normalize(String code) {
        return code == null ? "" : code.trim().toUpperCase();
    }

    static String newCode() {
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 6; i++) sb.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
        return sb.toString();
    }

    private static Quiz ownedQuiz(Optional<Quiz> found, CurrentUser organizer) {
        Quiz quiz = found.orElseThrow(() -> error(HttpStatus.NOT_FOUND, "form", NOT_FOUND));
        if (!quiz.getOrganizer().getId().equals(organizer.id())) throw error(HttpStatus.FORBIDDEN, "form", NOT_YOURS);
        return quiz;
    }

    private static FieldErrorsException error(HttpStatus status, String field, String message) {
        return new FieldErrorsException(status, Map.of(field, message));
    }
}
