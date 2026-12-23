package com.sahtek.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Rythme attendu corrigé par un Opérateur (FR-20) : il multiplie le rythme estimé de la politique « rythme ». */
class DemandFactorTest {

    private static final Instant NOW = Instant.parse("2027-01-04T11:30:00Z");
    private static final PortionParams GRILL = new PortionParams(10, 6, 48);
    private static final EngineParams PARAMS = new EngineParams(30, 30, 5, 30);
    private final RateLaunchPolicy policy = new RateLaunchPolicy(PARAMS, Map.of("escalope", GRILL));

    private LaunchInput input(int ready, double factor) {
        // 22 portions vendues dans la demi-heure écoulée : 0,73 par minute
        return new LaunchInput("escalope", ready, 0, List.of(new Sale(NOW.minusSeconds(600), 22)), NOW,
                NOW.minusSeconds(3600), factor);
    }

    @Test
    void sansCorrectionLeFacteurVautUn() {
        var in = new LaunchInput("escalope", 8, 0, List.of(new Sale(NOW.minusSeconds(600), 22)), NOW,
                NOW.minusSeconds(3600));
        assertThat(in.demandFactor()).isEqualTo(1.0);
        assertThat(policy.decide(in)).isEqualTo(policy.decide(input(8, 1.0)));
    }

    @Test
    void unRushAttenduRapprocheLaRuptureEtGrossitLeLot() {
        var normal = policy.decide(input(8, 1.0)).orElseThrow();
        var rush = policy.decide(input(8, 2.0)).orElseThrow();
        assertThat(rush.minutesUntilRupture()).isLessThan(normal.minutesUntilRupture());
        assertThat(rush.quantity()).isGreaterThanOrEqualTo(normal.quantity());
    }

    @Test
    void unRythmeCalmeEloigneLaRuptureJusquAEffacerLAlerte() {
        assertThat(policy.decide(input(8, 1.0))).isPresent();
        assertThat(policy.decide(input(8, 0.5))).isEmpty();
    }

    @Test
    void unFacteurNulOuNegatifEstRefuse() {
        assertThatThrownBy(() -> input(8, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> input(8, -1)).isInstanceOf(IllegalArgumentException.class);
    }
}
