package com.example.app.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;

/**
 * Prije svakog API poziva provjerava ima li endpoint {@link RequireRole} i, ako ima,
 * je li korisnik prijavljen i ima li dopuštenu ulogu.
 * Prijavljeni korisnik se spremi u request, pa ga controller može dohvatiti s {@link #currentUser}.
 */
@Component
public class AccessInterceptor implements HandlerInterceptor {

    static final String NOT_LOGGED_IN = "Nisi prijavljen";
    static final String FORBIDDEN = "Nemaš pristup ovoj stranici";
    private static final String REQUEST_ATTR = AccessInterceptor.class.getName() + ".user";

    private final LoginService loginService;
    private final ObjectMapper objectMapper;

    public AccessInterceptor(LoginService loginService, ObjectMapper objectMapper) {
        this.loginService = loginService;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (!(handler instanceof HandlerMethod method)) return true;

        RequireRole rule = Optional
                .ofNullable(AnnotatedElementUtils.findMergedAnnotation(method.getMethod(), RequireRole.class))
                .orElseGet(() -> AnnotatedElementUtils.findMergedAnnotation(method.getBeanType(), RequireRole.class));
        if (rule == null) return true; // javni endpoint

        Optional<CurrentUser> user = sessionUser(request);
        if (user.isEmpty()) {
            return deny(response, HttpStatus.UNAUTHORIZED, NOT_LOGGED_IN);
        }
        String[] allowed = rule.value();
        if (allowed.length > 0 && Arrays.stream(allowed).noneMatch(user.get().role()::equals)) {
            return deny(response, HttpStatus.FORBIDDEN, FORBIDDEN);
        }
        request.setAttribute(REQUEST_ATTR, user.get());
        return true;
    }

    /** Prijavljeni korisnik za trenutni zahtjev (postoji samo na endpointima s {@link RequireRole}). */
    public static CurrentUser currentUser(HttpServletRequest request) {
        return (CurrentUser) request.getAttribute(REQUEST_ATTR);
    }

    private Optional<CurrentUser> sessionUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object id = session == null ? null : session.getAttribute(AuthController.SESSION_USER_ID);
        if (!(id instanceof Long userId)) return Optional.empty();
        Optional<CurrentUser> user = loginService.findActive(userId);
        if (user.isEmpty()) session.invalidate(); // obrisan ili deaktiviran u međuvremenu
        return user;
    }

    private boolean deny(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), Map.of("errors", Map.of("form", message)));
        return false;
    }
}
