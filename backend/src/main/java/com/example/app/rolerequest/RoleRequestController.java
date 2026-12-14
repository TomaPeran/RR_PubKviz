package com.example.app.rolerequest;

import com.example.app.auth.AccessInterceptor;
import com.example.app.auth.RequireRole;
import com.example.app.user.Role;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Sudionik traži ulogu organizatora; administrator pregledava zahtjeve i odlučuje o njima. */
@RestController
public class RoleRequestController {

    private final RoleRequestService service;

    public RoleRequestController(RoleRequestService service) {
        this.service = service;
    }

    /**
     * Najnoviji vlastiti zahtjev, ili 204 ako ga korisnik nikad nije poslao. Otvoreno svakoj ulozi, jer je
     * nakon odobrenja korisnik već organizator, a frontend tako sazna da treba osvježiti ulogu.
     */
    @GetMapping("/api/role-requests/me")
    @RequireRole
    public ResponseEntity<RoleRequestResponse> mine(HttpServletRequest http) {
        return service.mine(AccessInterceptor.currentUser(http))
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/api/role-requests")
    @RequireRole(Role.PARTICIPANT)
    @ResponseStatus(HttpStatus.CREATED)
    public RoleRequestResponse submit(HttpServletRequest http) {
        return service.submit(AccessInterceptor.currentUser(http));
    }

    @GetMapping("/api/admin/role-requests")
    @RequireRole(Role.ADMINISTRATOR)
    public List<RoleRequestResponse> all() {
        return service.all();
    }

    @PostMapping("/api/admin/role-requests/{id}/approve")
    @RequireRole(Role.ADMINISTRATOR)
    public RoleRequestResponse approve(@PathVariable Long id, HttpServletRequest http) {
        return service.approve(id, AccessInterceptor.currentUser(http));
    }

    @PostMapping("/api/admin/role-requests/{id}/reject")
    @RequireRole(Role.ADMINISTRATOR)
    public RoleRequestResponse reject(@PathVariable Long id, HttpServletRequest http) {
        return service.reject(id, AccessInterceptor.currentUser(http));
    }
}
