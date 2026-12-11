package com.example.app.team;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.user.Role;
import com.example.app.user.User;
import com.example.app.user.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class TeamService {

    static final String NAME_TAKEN = "Tim s tim nazivom već postoji";
    static final String NOT_FOUND = "Tim ne postoji";
    static final String NOT_LEADER = "Tim može mijenjati samo njegov voditelj";
    static final String NO_SUCH_USER = "Ne postoji registrirani sudionik s tim korisničkim imenom ili e-mailom";
    static final String ALREADY_MEMBER = "Korisnik je već član tima";
    static final String NOT_MEMBER = "Korisnik nije član tima";
    static final String LEADER_STAYS = "Voditelj ne može ukloniti sebe iz tima";
    static final String HAS_REGISTRATIONS = "Tim se ne može obrisati jer je bio prijavljen na kviz";

    private final TeamRepository teams;
    private final UserRepository users;

    public TeamService(TeamRepository teams, UserRepository users) {
        this.teams = teams;
        this.users = users;
    }

    /** Novi tim; korisnik koji ga kreira postaje voditelj. Naziv je jedinstven bez obzira na velika i mala slova. */
    @Transactional
    public TeamResponse create(CreateTeamRequest request, CurrentUser user) {
        String name = request.name().trim();
        if (teams.existsByNameIgnoreCase(name)) {
            throw error(HttpStatus.CONFLICT, "name", NAME_TAKEN);
        }
        Team team = new Team(name, users.getReferenceById(user.id()));
        try {
            return TeamResponse.from(teams.saveAndFlush(team));
        } catch (DataIntegrityViolationException e) {
            // Drugi korisnik je u međuvremenu spremio isti naziv (indeks uq_team_name_lower).
            throw error(HttpStatus.CONFLICT, "name", NAME_TAKEN);
        }
    }

    /** Timovi u kojima je korisnik član, i oni koje vodi. */
    @Transactional(readOnly = true)
    public List<TeamResponse> mine(CurrentUser user) {
        return teams.findByMember(user.id()).stream().map(TeamResponse::from).toList();
    }

    /** Voditelj dodaje registriranog, aktivnog sudionika po korisničkom imenu ili e-mailu. */
    @Transactional
    public TeamResponse addMember(Long teamId, AddMemberRequest request, CurrentUser user) {
        Team team = ledTeam(teamId, user);
        // Organizator ili administrator dobije istu poruku kao nepostojeći korisnik,
        // da se dodavanjem u tim ne može otkriti koji računi s posebnim ulogama postoje.
        User member = findUser(request.login().trim())
                .filter(User::isActive)
                .filter(u -> Role.PARTICIPANT.equals(u.getRole().getName()))
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "login", NO_SUCH_USER));
        if (team.hasMember(member.getId())) {
            throw error(HttpStatus.CONFLICT, "login", ALREADY_MEMBER);
        }
        team.addMember(member);
        try {
            teams.flush();
        } catch (DataIntegrityViolationException e) {
            // Isti korisnik dodan istovremeno iz drugog zahtjeva (PK team_member).
            throw error(HttpStatus.CONFLICT, "login", ALREADY_MEMBER);
        }
        return TeamResponse.from(team);
    }

    /** Voditelj uklanja člana; sebe ne može ukloniti. */
    @Transactional
    public TeamResponse removeMember(Long teamId, Long memberId, CurrentUser user) {
        Team team = ledTeam(teamId, user);
        if (team.isLedBy(memberId)) {
            throw error(HttpStatus.CONFLICT, "form", LEADER_STAYS);
        }
        if (!team.hasMember(memberId)) {
            throw error(HttpStatus.NOT_FOUND, "form", NOT_MEMBER);
        }
        team.removeMember(memberId);
        return TeamResponse.from(team);
    }

    /** Voditelj briše tim zajedno s popisom članova. Tim prijavljen na kviz ne može se obrisati. */
    @Transactional
    public void delete(Long teamId, CurrentUser user) {
        Team team = ledTeam(teamId, user);
        try {
            teams.delete(team);
            teams.flush();
        } catch (DataIntegrityViolationException e) {
            // team_registration.team_id nema ON DELETE CASCADE: prijave na kvizove čuvaju povijest.
            throw error(HttpStatus.CONFLICT, "form", HAS_REGISTRATIONS);
        }
    }

    private Team ledTeam(Long teamId, CurrentUser user) {
        Team team = teams.findById(teamId).orElseThrow(() -> error(HttpStatus.NOT_FOUND, "form", NOT_FOUND));
        if (!team.isLedBy(user.id())) {
            throw error(HttpStatus.FORBIDDEN, "form", NOT_LEADER);
        }
        return team;
    }

    private Optional<User> findUser(String login) {
        return login.contains("@")
                ? users.findWithRoleByEmailIgnoreCase(login)
                : users.findWithRoleByUsernameIgnoreCase(login);
    }

    private static FieldErrorsException error(HttpStatus status, String field, String message) {
        return new FieldErrorsException(status, Map.of(field, message));
    }
}
