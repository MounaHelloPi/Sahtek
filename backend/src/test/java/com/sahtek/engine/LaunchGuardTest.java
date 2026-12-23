package com.sahtek.engine;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LaunchGuardTest {

    private static Launch launch(int quantity) {
        return new Launch(AlertLevel.URGENT, 5, quantity);
    }

    @Test
    void uneQuantiteDansLePlafondPasseTelleQuelle() {
        assertThat(LaunchGuard.validate(launch(8), 12)).contains(launch(8));
    }

    @Test
    void uneQuantiteAuDessusDuPlafondEstRamenee() {
        assertThat(LaunchGuard.validate(launch(20), 12)).contains(launch(12));
    }

    @Test
    void uneQuantiteNulleOuNegativeEstRefusee() {
        assertThat(LaunchGuard.validate(launch(0), 12)).isEmpty();
        assertThat(LaunchGuard.validate(launch(-3), 12)).isEmpty();
    }

    @Test
    void unPlafondInvalideRefuseLaProposition() {
        assertThat(LaunchGuard.validate(launch(4), 0)).isEmpty();
    }
}
