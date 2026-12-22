package com.sahtek.access;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Réglages d'accès au backoffice (CLAUDE.md règle 4). Valeurs SIMULÉES.
 *
 * @param maxFailedAttempts codes faux de suite avant blocage du compte
 * @param lockoutMinutes    durée du blocage
 * @param sessionMaxHours   durée absolue d'une session ; l'inactivité est réglée par {@code server.servlet.session.timeout}
 * @param demoEnabled       crée les comptes de démonstration au démarrage si la table est vide (à couper en déploiement)
 * @param demoAccounts      comptes de démonstration SIMULÉS ; les codes viennent de variables d'environnement
 */
@ConfigurationProperties(prefix = "sahtek.access")
public record AccessProperties(int maxFailedAttempts, int lockoutMinutes, int sessionMaxHours, boolean demoEnabled,
                               List<DemoAccount> demoAccounts) {

    public record DemoAccount(String name, String role, String pin) {}

    public AccessProperties {
        demoAccounts = demoAccounts == null ? List.of() : demoAccounts;
    }
}
