package com.example.app.live;

import com.example.app.auth.AccessInterceptor;
import com.example.app.auth.AuthController;
import com.example.app.auth.LoginService;
import com.example.app.auth.RequireRole;
import com.example.app.live.LiveDtos.*;
import com.example.app.user.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

/**
 * Igranje s mobitela. Pridruživanje ({@code /api/join/...}) je javno: tko skenira QR kod ne mora imati račun.
 * Odgovaranje traži prijavu (gostujući račun dobiven pridruživanjem), a QR kod i prezentacija organizatora.
 */
@RestController
public class LiveController {

    private final LiveService live;
    private final LoginService loginService;

    public LiveController(LiveService live, LoginService loginService) {
        this.live = live;
        this.loginService = loginService;
    }

    /** Organizator: kod za QR kviza. */
    @PostMapping("/api/quizzes/{quizId}/join-code")
    @RequireRole(Role.ORGANIZER)
    public JoinCodeResponse joinCode(@PathVariable Long quizId, HttpServletRequest http) {
        return live.joinCode(quizId, AccessInterceptor.currentUser(http));
    }

    /** Javno: podaci za stranicu na koju vodi QR kod. */
    @GetMapping("/api/join/{code}")
    public JoinInfoResponse joinInfo(@PathVariable String code, HttpServletRequest http) {
        return live.joinInfo(code, sessionUserId(http));
    }

    /** Javno: pridruživanje tima; mobitel nakon toga ostaje prijavljen kao voditelj tog tima. */
    @PostMapping("/api/join/{code}")
    public JoinResponse join(@PathVariable String code, @Valid @RequestBody JoinRequest request,
                             HttpServletRequest http) {
        LiveService.Joined joined = live.join(code, request, sessionUserId(http));
        HttpSession session = http.getSession(true);
        http.changeSessionId(); // novi ID sesije nakon prijave, kao kod obične prijave
        session.setAttribute(AuthController.SESSION_USER_ID, joined.userId());
        return joined.response();
    }

    /** Mobitel voditelja tima: trenutno pitanje (osvježava se svake dvije sekunde). */
    @GetMapping("/api/quizzes/{quizId}/live")
    @RequireRole
    public LiveStateResponse state(@PathVariable Long quizId, HttpServletRequest http) {
        return live.state(quizId, AccessInterceptor.currentUser(http));
    }

    /** Mobitel voditelja tima: odgovor na trenutno pitanje. */
    @PostMapping("/api/quizzes/{quizId}/live/answer")
    @RequireRole
    public LiveStateResponse answer(@PathVariable Long quizId, @Valid @RequestBody AnswerRequest request,
                                    HttpServletRequest http) {
        return live.answer(quizId, request, AccessInterceptor.currentUser(http));
    }

    /** Prezentacija: koje je pitanje na ekranu i je li odgovor otkriven. */
    @PutMapping("/api/quizzes/{quizId}/live/present")
    @RequireRole(Role.ORGANIZER)
    public LiveStatsResponse present(@PathVariable Long quizId, @Valid @RequestBody PresentRequest request,
                                     HttpServletRequest http) {
        return live.present(quizId, request, AccessInterceptor.currentUser(http));
    }

    /** Prezentacija: koliko je timova odgovorilo na trenutno pitanje. */
    @GetMapping("/api/quizzes/{quizId}/live/stats")
    @RequireRole(Role.ORGANIZER)
    public LiveStatsResponse stats(@PathVariable Long quizId, HttpServletRequest http) {
        return live.stats(quizId, AccessInterceptor.currentUser(http));
    }

    /** Prijavljeni (aktivni) korisnik iz sesije, ako ga ima; za javne endpointe. */
    private Optional<Long> sessionUserId(HttpServletRequest http) {
        HttpSession session = http.getSession(false);
        Object id = session == null ? null : session.getAttribute(AuthController.SESSION_USER_ID);
        return id instanceof Long userId
                ? loginService.findActive(userId).map(u -> u.id())
                : Optional.empty();
    }
}
