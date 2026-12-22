package com.sahtek.access;

import java.time.Clock;
import org.springframework.mock.web.MockHttpSession;

/**
 * Sessions de test pour le backoffice : un compte de démonstration déjà créé au démarrage, sans passer par la
 * connexion (qui écrit dans le journal). Les tests de connexion, eux, passent par {@code /api/auth/login}.
 */
public final class Sessions {

    private Sessions() {}

    /** Karim (cuisine), Salma (opérateur) ou Mouna (admin) : les comptes de démonstration d'application.yml. */
    public static MockHttpSession as(String accountId, Role role, Clock clock) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AccessInterceptor.SESSION_KEY,
                new SessionUser(accountId, accountId, role, clock.instant()));
        return session;
    }

    public static MockHttpSession cuisine(Clock clock) {
        return as("karim", Role.CUISINE, clock);
    }

    public static MockHttpSession operateur(Clock clock) {
        return as("salma", Role.OPERATEUR, clock);
    }

    public static MockHttpSession admin(Clock clock) {
        return as("mouna", Role.ADMIN, clock);
    }
}
