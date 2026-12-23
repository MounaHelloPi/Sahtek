package com.sahtek.engine;

import java.util.Optional;

/**
 * Garde-fou du moteur (FR-18, ADR 0004) : l'assistant propose, le moteur dispose. Une proposition de lot est
 * ramenée au plafond de lot de la portion ; une quantité nulle ou négative est refusée. Calcul pur.
 */
public final class LaunchGuard {

    private LaunchGuard() {}

    public static Optional<Launch> validate(Launch proposed, int maxBatch) {
        if (proposed == null || proposed.quantity() < 1 || maxBatch < 1) {
            return Optional.empty();
        }
        if (proposed.quantity() <= maxBatch) {
            return Optional.of(proposed);
        }
        return Optional.of(new Launch(proposed.level(), proposed.minutesUntilRupture(), maxBatch));
    }
}
