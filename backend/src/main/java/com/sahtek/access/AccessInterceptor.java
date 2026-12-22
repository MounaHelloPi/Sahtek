package com.sahtek.access;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Vérifie sur chaque appel (et pas seulement en cachant des boutons) que le compte est connecté, toujours actif,
 * et que son rôle actuel suffit. Le rôle est relu en base : un changement de rôle joue tout de suite.
 */
@Component
public class AccessInterceptor implements HandlerInterceptor {

    public static final String SESSION_KEY = "sahtek.user";
    public static final String REQUEST_KEY = "sahtek.currentUser";

    private final AccountService accounts;
    private final AccessProperties props;
    private final Clock clock;

    public AccessInterceptor(AccountService accounts, AccessProperties props, Clock clock) {
        this.accounts = accounts;
        this.props = props;
        this.clock = clock;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        RequiresRole required = method.getMethodAnnotation(RequiresRole.class);
        if (required == null) {
            required = method.getBeanType().getAnnotation(RequiresRole.class);
        }
        if (required == null) {
            return true;
        }
        Optional<SessionUser> user = currentUser(request);
        if (user.isEmpty()) {
            reject(response, HttpServletResponse.SC_UNAUTHORIZED, "Connexion requise.");
            return false;
        }
        if (!user.get().role().atLeast(required.value())) {
            reject(response, HttpServletResponse.SC_FORBIDDEN, "Ton rôle ne permet pas cette action.");
            return false;
        }
        request.setAttribute(REQUEST_KEY, user.get());
        return true;
    }

    /** Session valide : connectée, pas expirée (durée absolue), compte encore actif ; rôle relu en base. */
    public Optional<SessionUser> currentUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute(SESSION_KEY) instanceof SessionUser stored)) {
            return Optional.empty();
        }
        boolean expired = Duration.between(stored.loginAt(), clock.instant()).compareTo(
                Duration.ofHours(props.sessionMaxHours())) >= 0;
        Optional<Account> account = expired ? Optional.empty() : accounts.find(stored.accountId());
        if (account.isEmpty() || !account.get().active()) {
            session.invalidate();
            return Optional.empty();
        }
        return Optional.of(new SessionUser(account.get().id(), account.get().name(), account.get().role(),
                stored.loginAt()));
    }

    private static void reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\":\"" + message + "\"}");
    }
}
