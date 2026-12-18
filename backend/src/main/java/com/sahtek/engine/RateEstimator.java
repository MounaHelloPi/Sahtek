package com.sahtek.engine;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Rythme de vente en portions par minute : moyenne glissante sur une fenêtre récente (FR-7). */
public final class RateEstimator {

    private RateEstimator() {}

    /**
     * Rythme avec correction de début de service : tant que le temps écoulé depuis {@code historyStart} est
     * inférieur à la fenêtre, on divise par ce temps écoulé (au moins {@code minWindowMinutes}) au lieu de la
     * fenêtre entière, ce qui évite de sous-estimer le rythme au démarrage.
     */
    public static double perMinute(List<Sale> sales, Instant now, Instant historyStart, int windowMinutes,
                                   int minWindowMinutes) {
        if (windowMinutes <= 0 || minWindowMinutes <= 0) {
            throw new IllegalArgumentException("La fenêtre doit être positive");
        }
        double elapsed = Duration.between(historyStart, now).toSeconds() / 60.0;
        double effective = Math.min(windowMinutes, Math.max(minWindowMinutes, elapsed));
        Instant from = now.minusSeconds(Math.round(effective * 60));
        long total = sales.stream()
                .filter(s -> s.at().isAfter(from) && !s.at().isAfter(now))
                .mapToLong(Sale::quantity)
                .sum();
        return total / effective;
    }

    /**
     * Somme des quantités vendues dans la fenêtre {@code ]now - fenêtre ; now]}, divisée par la durée de la
     * fenêtre. En début de service, la fenêtre n'est pas pleine : le rythme est alors sous-estimé, ce que
     * le simulateur mesure au lieu de le masquer.
     */
    public static double perMinute(List<Sale> sales, Instant now, int windowMinutes) {
        if (windowMinutes <= 0) {
            throw new IllegalArgumentException("La fenêtre doit être positive");
        }
        Instant from = now.minus(Duration.ofMinutes(windowMinutes));
        long total = sales.stream()
                .filter(s -> s.at().isAfter(from) && !s.at().isAfter(now))
                .mapToLong(Sale::quantity)
                .sum();
        return (double) total / windowMinutes;
    }
}
