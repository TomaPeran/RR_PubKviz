package com.example.app.team;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.quiz.AvailableQuizService;
import com.example.app.quiz.Quiz;
import com.example.app.quiz.QuizRepository;
import com.example.app.quiz.QuizService;
import com.example.app.score.Ranking;
import com.example.app.score.ScoreService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Prijava tima na kviz (T-21). */
@Service
public class TeamRegistrationService {

    static final String QUIZ_NOT_FOUND = "Kviz ne postoji";
    static final String NOT_LEADER = "Tim na kviz može prijaviti samo njegov voditelj";
    static final String CANCELLED = "Kviz je otkazan, prijava nije moguća";
    static final String STARTED = "Kviz je već započeo, prijava nije moguća";
    static final String ALREADY_REGISTERED = "Tim je već prijavljen na ovaj kviz";
    static final String NOT_LEADER_CANCEL = "Prijavu može otkazati samo voditelj tima";
    static final String QUIZ_CANCELLED = "Kviz je otkazan";
    static final String STARTED_CANCEL = "Kviz je već započeo, prijava se više ne može otkazati";
    static final String NOT_REGISTERED = "Tim nije prijavljen na ovaj kviz";
    static final String NOT_YOUR_QUIZ = "Prijavljene timove može vidjeti samo organizator koji je kreirao kviz";

    private final TeamRegistrationRepository registrations;
    private final TeamRepository teams;
    private final QuizRepository quizzes;
    private final QuizService quizService;
    private final AvailableQuizService availableQuizService;
    private final ScoreService scoreService;

    public TeamRegistrationService(TeamRegistrationRepository registrations, TeamRepository teams,
                                   QuizRepository quizzes, QuizService quizService,
                                   AvailableQuizService availableQuizService, ScoreService scoreService) {
        this.registrations = registrations;
        this.teams = teams;
        this.quizzes = quizzes;
        this.quizService = quizService;
        this.availableQuizService = availableQuizService;
        this.scoreService = scoreService;
    }

    /**
     * Voditelj prijavljuje svoj tim na otvoren kviz koji još nije počeo i ima slobodnih mjesta.
     * Kviz je zaključan do kraja transakcije, da dvije istovremene prijave ne zauzmu isto zadnje mjesto.
     */
    @Transactional
    public TeamRegistrationResponse register(Long quizId, RegisterTeamRequest request, CurrentUser user) {
        Quiz quiz = quizzes.findByIdForUpdate(quizId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, QUIZ_NOT_FOUND));
        Team team = teams.findById(request.teamId())
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, TeamService.NOT_FOUND));
        if (!team.isLedBy(user.id())) throw error(HttpStatus.FORBIDDEN, NOT_LEADER);
        if (Quiz.CANCELLED.equals(quiz.getStatus())) throw error(HttpStatus.CONFLICT, CANCELLED);
        if (!quiz.isChangeable()) throw error(HttpStatus.CONFLICT, STARTED);
        Optional<TeamRegistration> existing = registrations.findByTeamIdAndQuizId(team.getId(), quizId);
        if (existing.filter(TeamRegistration::isActive).isPresent()) {
            throw error(HttpStatus.CONFLICT, ALREADY_REGISTERED);
        }
        quizService.requireFreeSpot(quiz);
        try {
            existing.ifPresentOrElse(TeamRegistration::reactivate, () -> registrations.save(new TeamRegistration(team, quiz)));
            registrations.flush();
        } catch (DataIntegrityViolationException e) {
            // Isti tim prijavljen istovremeno iz drugog zahtjeva (uq_registration_team_quiz).
            throw error(HttpStatus.CONFLICT, ALREADY_REGISTERED);
        }
        return new TeamRegistrationResponse(team.getId(), team.getName(), availableQuizService.details(quizId));
    }

    /**
     * Voditelj otkazuje prijavu svog tima prije početka kviza; mjesto na kvizu se oslobađa.
     * Kviz je zaključan kao i kod prijave, da se otkazivanje i prijava drugog tima ne isprepletu.
     */
    @Transactional
    public TeamRegistrationResponse cancel(Long quizId, Long teamId, CurrentUser user) {
        Quiz quiz = quizzes.findByIdForUpdate(quizId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, QUIZ_NOT_FOUND));
        Team team = teams.findById(teamId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, TeamService.NOT_FOUND));
        if (!team.isLedBy(user.id())) throw error(HttpStatus.FORBIDDEN, NOT_LEADER_CANCEL);
        if (Quiz.CANCELLED.equals(quiz.getStatus())) throw error(HttpStatus.CONFLICT, QUIZ_CANCELLED);
        if (!quiz.isChangeable()) throw error(HttpStatus.CONFLICT, STARTED_CANCEL);
        TeamRegistration registration = registrations.findByTeamIdAndQuizId(teamId, quizId)
                .filter(TeamRegistration::isActive)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, NOT_REGISTERED));
        registration.cancel();
        registrations.flush();
        return new TeamRegistrationResponse(team.getId(), team.getName(), availableQuizService.details(quizId));
    }

    /** Timovi koje korisnik vodi, s oznakom jesu li već prijavljeni na kviz. */
    @Transactional(readOnly = true)
    public List<TeamRegistrationResponse.LedTeam> ledTeams(Long quizId, CurrentUser user) {
        Set<Long> registered = new HashSet<>(registrations.findTeamIdsLedByUserForQuiz(quizId, user.id()));
        return teams.findLedBy(user.id()).stream()
                .map(t -> new TeamRegistrationResponse.LedTeam(t.getId(), t.getName(), registered.contains(t.getId())))
                .toList();
    }

    /**
     * Povijest kvizova: završeni kvizovi na kojima je sudjelovao tim kojem korisnik pripada, od najnovijeg,
     * s mjestom i bodovima tima (rezultati su dostupni tek nakon završetka). Poredak kviza računa se jednom
     * i kad je na istom kvizu bilo više korisnikovih timova.
     */
    @Transactional(readOnly = true)
    public List<TeamResultResponse> myResults(CurrentUser user) {
        Map<Long, Map<Long, Ranking.Ranked<TeamRegistration>>> placesByQuiz = new HashMap<>();
        return registrations.findFinishedForMember(user.id()).stream()
                .map(r -> {
                    Ranking.Ranked<TeamRegistration> place = placesByQuiz
                            .computeIfAbsent(r.getQuiz().getId(), scoreService::placesByRegistration)
                            .get(r.getId());
                    return TeamResultResponse.from(r, place.rank(), place.total());
                })
                .toList();
    }

    /** Aktivno prijavljeni timovi s brojem članova; vidi ih samo organizator koji je kreirao kviz. */
    @Transactional(readOnly = true)
    public RegisteredTeamsResponse registeredTeams(Long quizId, CurrentUser organizer) {
        Quiz quiz = quizzes.findById(quizId).orElseThrow(() -> error(HttpStatus.NOT_FOUND, QUIZ_NOT_FOUND));
        if (!quiz.getOrganizer().getId().equals(organizer.id())) throw error(HttpStatus.FORBIDDEN, NOT_YOUR_QUIZ);
        List<RegisteredTeamsResponse.RegisteredTeam> list = registrations
                .findByQuizIdAndStatusOrderByRegisteredAtAsc(quizId, TeamRegistration.ACTIVE).stream()
                .map(RegisteredTeamsResponse.RegisteredTeam::from)
                .toList();
        return new RegisteredTeamsResponse(quiz.getId(), quiz.getName(), quiz.getStatus(),
                list.size(), quiz.getMaxTeams(), list);
    }

    private static FieldErrorsException error(HttpStatus status, String message) {
        return new FieldErrorsException(status, Map.of("form", message));
    }
}
