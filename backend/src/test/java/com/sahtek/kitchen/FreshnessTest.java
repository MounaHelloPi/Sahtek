package com.sahtek.kitchen;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class FreshnessTest {

    private static final Instant READY = Instant.parse("2027-01-04T11:00:00Z");

    @Test
    void sansMomentDePretLAgeNEstPasSuivi() {
        assertThat(Freshness.of(null, READY, 120, 75)).isEqualTo(Freshness.UNKNOWN);
    }

    @Test
    void lesSeuilsDeFraicheurSuiventLaDureeMaxEtLePourcentageDAlerte() {
        assertThat(Freshness.of(READY, READY.plusSeconds(89 * 60), 120, 75)).isEqualTo(Freshness.FRESH);
        assertThat(Freshness.of(READY, READY.plusSeconds(90 * 60), 120, 75)).isEqualTo(Freshness.ADVANCED);
        assertThat(Freshness.of(READY, READY.plusSeconds(119 * 60), 120, 75)).isEqualTo(Freshness.ADVANCED);
        assertThat(Freshness.of(READY, READY.plusSeconds(120 * 60), 120, 75)).isEqualTo(Freshness.EXPIRED);
    }

    @Test
    void unInstantAvantLePretNedonnePasUnAgeNegatif() {
        assertThat(Freshness.of(READY, READY.minusSeconds(600), 120, 75)).isEqualTo(Freshness.FRESH);
    }
}
