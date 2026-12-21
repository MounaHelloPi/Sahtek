package com.sahtek.kitchen;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Depuis quand chaque alerte attend une confirmation « lancé » (FR-14). Une alerte disparaît quand un lot la couvre :
 * son suivi s'arrête alors. Suivi en mémoire, depuis la première consultation de l'alerte (un redémarrage le remet à zéro).
 */
public final class UnconfirmedAlerts {

    private final Map<String, Instant> since = new HashMap<>();

    /** Met à jour avec les alertes actives à {@code now} et renvoie l'instant de première apparition de chacune. */
    public synchronized Map<String, Instant> update(Set<String> alertingPortionIds, Instant now) {
        since.keySet().retainAll(alertingPortionIds);
        for (String id : alertingPortionIds) {
            since.putIfAbsent(id, now);
        }
        return Map.copyOf(since);
    }

    /** Minutes écoulées depuis la première apparition, arrondies à l'entier inférieur. */
    public static long minutesSince(Instant since, Instant now) {
        return Math.max(0, Duration.between(since, now).toMinutes());
    }
}
