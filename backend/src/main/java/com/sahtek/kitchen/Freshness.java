package com.sahtek.kitchen;

import java.time.Duration;
import java.time.Instant;

/** Fraîcheur d'un bac au regard de sa durée max de qualité (FR-10, FR-43). Calcul pur. */
public enum Freshness {
    FRESH("Frais"),
    ADVANCED("Fraîcheur avancée"),
    EXPIRED("Durée max dépassée"),
    /** Moment de prêt inconnu : l'âge n'est pas suivi. */
    UNKNOWN("Âge inconnu");

    private final String label;

    Freshness(String label) {
        this.label = label;
    }

    /** Libellé affiché : l'état se lit en toutes lettres, jamais à la couleur seule (SPEC § 6b). */
    public String label() {
        return label;
    }

    public static Freshness of(Instant readyAt, Instant now, int maxQualityMinutes, int warningPercent) {
        if (readyAt == null) {
            return UNKNOWN;
        }
        long age = Math.max(0, Duration.between(readyAt, now).toMinutes());
        if (age >= maxQualityMinutes) {
            return EXPIRED;
        }
        if (age * 100 >= (long) maxQualityMinutes * warningPercent) {
            return ADVANCED;
        }
        return FRESH;
    }
}
