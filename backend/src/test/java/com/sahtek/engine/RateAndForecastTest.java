package com.sahtek.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class RateAndForecastTest {

    private static final Instant NOW = Instant.parse("2027-01-04T12:00:00Z");

    @Test
    void rythmeEstLaMoyenneGlissanteSurLaFenetre() {
        var sales = List.of(
                new Sale(NOW.minusSeconds(5 * 60), 6),
                new Sale(NOW.minusSeconds(20 * 60), 4),
                new Sale(NOW.minusSeconds(31 * 60), 100)); // hors fenêtre de 30 min
        assertThat(RateEstimator.perMinute(sales, NOW, 30)).isCloseTo(10.0 / 30, within(1e-9));
    }

    @Test
    void borneBasseExclueBorneHauteIncluse() {
        var sales = List.of(new Sale(NOW.minusSeconds(30 * 60), 5), new Sale(NOW, 3));
        assertThat(RateEstimator.perMinute(sales, NOW, 30)).isCloseTo(3.0 / 30, within(1e-9));
    }

    @Test
    void ventesFuturesIgnorees() {
        assertThat(RateEstimator.perMinute(List.of(new Sale(NOW.plusSeconds(60), 9)), NOW, 30)).isZero();
    }

    @Test
    void fenetreNulleRefusee() {
        assertThatThrownBy(() -> RateEstimator.perMinute(List.of(), NOW, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tempsAvantRuptureDependDuRythme() {
        assertThat(RuptureForecast.minutesUntilRupture(12, 2.0)).isEqualTo(6.0);
        assertThat(RuptureForecast.minutesUntilRupture(12, 0.5)).isEqualTo(24.0);
        assertThat(RuptureForecast.minutesUntilRupture(12, 0)).isEqualTo(Double.POSITIVE_INFINITY);
        assertThat(RuptureForecast.minutesUntilRupture(0, 3)).isZero();
    }

    @Test
    void debutDeServiceOnDiviseParLeTempsEcouleSansDescendreSousLePlancher() {
        var sales = List.of(new Sale(NOW.minusSeconds(60), 10));
        Instant start = NOW.minusSeconds(5 * 60);
        // 5 min écoulées, fenêtre 30 : 10 portions / 5 min = 2 par minute (au lieu de 10/30)
        assertThat(RateEstimator.perMinute(sales, NOW, start, 30, 1)).isCloseTo(2.0, within(1e-9));
        // plancher 10 min : 10 / 10 = 1 par minute
        assertThat(RateEstimator.perMinute(sales, NOW, start, 30, 10)).isCloseTo(1.0, within(1e-9));
        // plancher égal à la fenêtre : pas de correction, comportement d'origine
        assertThat(RateEstimator.perMinute(sales, NOW, start, 30, 30)).isCloseTo(10.0 / 30, within(1e-9));
    }

    @Test
    void fenetrePleineLaCorrectionNeChangeRien() {
        var sales = List.of(new Sale(NOW.minusSeconds(60), 6), new Sale(NOW.minusSeconds(40 * 60), 50));
        Instant start = NOW.minusSeconds(2 * 3600);
        assertThat(RateEstimator.perMinute(sales, NOW, start, 30, 5)).isEqualTo(RateEstimator.perMinute(sales, NOW, 30));
    }
}
