package com.sahtek.engine;

import java.util.Optional;

/**
 * Règle d'alerte de la tranche 1 : seuil fixe par portion. Calcul pur, sans dépendance à un autre
 * module (CLAUDE.md). Le calcul « temps avant rupture » (FR-7, FR-8) le remplacera à la tranche 2.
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
