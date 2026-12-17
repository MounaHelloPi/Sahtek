package com.sahtek.engine;

import java.util.Optional;

/**
 * Règle d'alerte à seuil fixe (« à N restantes ») : c'est la baseline naïve que le simulateur compare au
 * moteur (FR-22). La politique du moteur, qui dépend du rythme de vente, est {@link AlertPolicy}.
 */
public final class AlertRule {

    private AlertRule() {}

    public static Optional<AlertLevel> evaluate(int remaining, int threshold) {
        if (threshold < 0) {
            throw new IllegalArgumentException("Le seuil ne peut pas être négatif");
        }
        if (remaining <= 0) {
            return Optional.of(AlertLevel.OUT);
        }
        if (remaining * 2 <= threshold) {
            return Optional.of(AlertLevel.URGENT);
        }
        if (remaining <= threshold) {
            return Optional.of(AlertLevel.SOON);
        }
        return Optional.empty();
    }
}
