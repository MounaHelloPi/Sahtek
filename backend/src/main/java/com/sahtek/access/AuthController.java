package com.sahtek.access;

import com.sahtek.access.AccountService.LoginResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Connexion au backoffice : prénom et code personnel. Le client n'a aucun compte ici. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    public record LoginRequest(String name, String pin) {}

    public record Me(String id, String name, String role, String roleLabel) {
        static Me of(SessionUser u) {
            return new Me(u.accountId(), u.name(), u.role().id(), u.role().label());
        }
    }

    private final AccountService accounts;
    private final AccessInterceptor access;
    private final Clock clock;

    public AuthController(AccountService accounts, AccessInterceptor access, Clock clock) {
        this.accounts = accounts;
        this.access = access;
        this.clock = clock;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest body, HttpServletRequest request) {
        LoginResult result = accounts.login(body.name(), body.pin());
        switch (result.outcome()) {
            case BLOCKED:
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("message",
                        "Trop d’essais : compte bloqué quelques minutes.", "blockedUntil",
                        result.blockedUntil().toString()));
            case BAD_CREDENTIALS:
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("message", "Prénom ou code incorrect."));
            default:
                // Nouvelle session à chaque connexion : pas de fixation de session.
                HttpSession old = request.getSession(false);
                if (old != null) {
                    old.invalidate();
                }
                Account a = result.account();
                SessionUser user = new SessionUser(a.id(), a.name(), a.role(), clock.instant());
                request.getSession(true).setAttribute(AccessInterceptor.SESSION_KEY, user);
                return ResponseEntity.ok(Me.of(user));
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(HttpServletRequest request) {
        return access.currentUser(request).<ResponseEntity<?>>map(u -> ResponseEntity.ok(Me.of(u)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("message", "Connexion requise.")));
    }
}
