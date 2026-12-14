package com.example.app.rolerequest;

import com.example.app.auth.CurrentUser;
import com.example.app.auth.FieldErrorsException;
import com.example.app.user.Role;
import com.example.app.user.RoleRepository;
import com.example.app.user.User;
import com.example.app.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Zahtjevi sudionika za ulogu Organizator i odluke administratora o njima. */
@Service
public class RoleRequestService {

    static final String USER_NOT_FOUND = "Korisnik ne postoji";
    static final String NOT_PARTICIPANT = "Zahtjev za ulogu organizatora može poslati samo sudionik";
    static final String ALREADY_PENDING = "Zahtjev je već poslan i čeka odluku administratora";
    static final String REQUEST_NOT_FOUND = "Zahtjev ne postoji";
    static final String ALREADY_DECIDED = "O ovom zahtjevu je već odlučeno";
    static final String NO_LONGER_PARTICIPANT = "Korisnik više nije sudionik, zahtjev se može samo odbiti";

    private final RoleRequestRepository requests;
    private final UserRepository users;
    private final RoleRepository roles;

    public RoleRequestService(RoleRequestRepository requests, UserRepository users, RoleRepository roles) {
        this.requests = requests;
        this.users = users;
        this.roles = roles;
    }

    /** Najnoviji zahtjev korisnika, ako ga je ikad poslao. */
    @Transactional(readOnly = true)
    public Optional<RoleRequestResponse> mine(CurrentUser user) {
        return requests.findFirstByUserIdOrderByRequestedAtDescIdDesc(user.id()).map(RoleRequestResponse::from);
    }

    /**
     * Sudionik šalje zahtjev; novi je moguć i nakon odbijenog, ali ne dok jedan čeka odluku.
     * Korisnik je zaključan do kraja transakcije, da dva istovremena slanja ne stvore dva zahtjeva.
     */
    @Transactional
    public RoleRequestResponse submit(CurrentUser user) {
        User u = users.findWithRoleByIdForUpdate(user.id())
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, USER_NOT_FOUND));
        if (!Role.PARTICIPANT.equals(u.getRole().getName())) throw error(HttpStatus.CONFLICT, NOT_PARTICIPANT);
        if (requests.existsByUserIdAndStatus(u.getId(), RoleRequest.PENDING)) {
            throw error(HttpStatus.CONFLICT, ALREADY_PENDING);
        }
        return RoleRequestResponse.from(requests.save(new RoleRequest(u, OffsetDateTime.now())));
    }

    @Transactional(readOnly = true)
    public List<RoleRequestResponse> all() {
        return requests.findAllForAdmin().stream().map(RoleRequestResponse::from).toList();
    }

    /** Odobrenje: korisnik odmah dobiva ulogu Organizator (sesija čita ulogu iz baze pri svakom zahtjevu). */
    @Transactional
    public RoleRequestResponse approve(Long requestId, CurrentUser admin) {
        RoleRequest request = pending(requestId);
        User user = request.getUser();
        // Odobrenje ne smije promijeniti ulogu korisniku kojem ju je administrator u međuvremenu promijenio.
        if (!Role.PARTICIPANT.equals(user.getRole().getName())) throw error(HttpStatus.CONFLICT, NO_LONGER_PARTICIPANT);
        user.setRole(roles.findByName(Role.ORGANIZER).orElseThrow());
        request.decide(RoleRequest.APPROVED, users.getReferenceById(admin.id()), OffsetDateTime.now());
        return RoleRequestResponse.from(request);
    }

    @Transactional
    public RoleRequestResponse reject(Long requestId, CurrentUser admin) {
        RoleRequest request = pending(requestId);
        request.decide(RoleRequest.REJECTED, users.getReferenceById(admin.id()), OffsetDateTime.now());
        return RoleRequestResponse.from(request);
    }

    private RoleRequest pending(Long requestId) {
        RoleRequest request = requests.findByIdForUpdate(requestId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, REQUEST_NOT_FOUND));
        if (!request.isPending()) throw error(HttpStatus.CONFLICT, ALREADY_DECIDED);
        return request;
    }

    private static FieldErrorsException error(HttpStatus status, String message) {
        return new FieldErrorsException(status, Map.of("form", message));
    }
}
