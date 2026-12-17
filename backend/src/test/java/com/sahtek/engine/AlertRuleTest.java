package com.sahtek.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class AlertRuleTest {

    @Test
    void pasDAlerteAuDessusDuSeuil() {
        assertThat(AlertRule.evaluate(9, 8)).isEmpty();
    }

    @Test
    void bientotAuSeuil() {
        assertThat(AlertRule.evaluate(8, 8)).contains(AlertLevel.SOON);
        assertThat(AlertRule.evaluate(5, 8)).contains(AlertLevel.SOON);
    }

    @Test
    void urgentSousLaMoitieDuSeuil() {
        assertThat(AlertRule.evaluate(4, 8)).contains(AlertLevel.URGENT);
        assertThat(AlertRule.evaluate(1, 8)).contains(AlertLevel.URGENT);
    }

    @Test
    void epuiseAZeroOuMoins() {
        assertThat(AlertRule.evaluate(0, 8)).contains(AlertLevel.OUT);
        assertThat(AlertRule.evaluate(-1, 8)).contains(AlertLevel.OUT);
    }

    @Test
    void seuilNegatifRefuse() {
        assertThatThrownBy(() -> AlertRule.evaluate(3, -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void libellesNonVides() {
        for (AlertLevel level : AlertLevel.values()) {
            assertThat(level.label()).isNotBlank();
        }
    }
}
