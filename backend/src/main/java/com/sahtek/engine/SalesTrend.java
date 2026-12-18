package com.sahtek.engine;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Vitesse de vente lissée et pente. La vitesse est la moyenne sur la fenêtre ; la pente compare la
 * demi-fenêtre récente à la demi-fenêtre précédente. Tant que la fenêtre n'est pas pleine (début de service),
 * la vitesse est calculée sur le temps écoulé et la pente vaut 0 : l'absence de ventes avant l'ouverture n'est
 * pas une tendance.
 */
public final class SalesTrend {

    /** {@code speed} en portions par minute ; {@code slope} en portions par minute et par minute. */
    public record Trend(double speed, double slope) {}

    private SalesTrend() {}

    public static Trend estimate(List<Sale> sales, Instant now, Instant historyStart, int windowMinutes) {
        if (windowMinutes <= 0) {
            throw new IllegalArgumentException("La fenêtre doit être positive");
        }
        long elapsedSeconds = Math.max(60, Duration.between(historyStart, now).getSeconds());
        long windowSeconds = windowMinutes * 60L;
        if (elapsedSeconds < windowSeconds) {
            return new Trend(sumBetween(sales, now.minusSeconds(elapsedSeconds), now) / (elapsedSeconds / 60.0), 0);
        }
        long halfSeconds = windowSeconds / 2;
        Instant mid = now.minusSeconds(halfSeconds);
        double halfMinutes = halfSeconds / 60.0;
        double recent = sumBetween(sales, mid, now) / halfMinutes;
        double previous = sumBetween(sales, now.minusSeconds(windowSeconds), mid) / halfMinutes;
        double speed = sumBetween(sales, now.minusSeconds(windowSeconds), now) / windowMinutes;
        return new Trend(speed, (recent - previous) / halfMinutes);
    }

    /** Somme des quantités vendues dans {@code ]from ; to]}. */
    private static double sumBetween(List<Sale> sales, Instant from, Instant to) {
        return sales.stream().filter(s -> s.at().isAfter(from) && !s.at().isAfter(to)).mapToLong(Sale::quantity).sum();
    }
}
