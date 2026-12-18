package com.sahtek.engine;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BatchSizerAndPolicyTest {

    private static final PortionParams GRILL = new PortionParams(10, 6, 48);
    private static final EngineParams PARAMS = new EngineParams(30, 30, 5, 30);

    @Test
    void lotArrondiAuMultipleDeCapacite() {
        assertThat(BatchSizer.size(1.0, 30, GRILL)).isEqualTo(30); // besoin 30, multiple de 6
        assertThat(BatchSizer.size(1.1, 30, GRILL)).isEqualTo(36); // besoin 33 -> 36
    }

    @Test
    void lotPlafonne() {
        assertThat(BatchSizer.size(10.0, 30, GRILL)).isEqualTo(48);
    }

    @Test
    void lotMinimumUneCapacite() {
        assertThat(BatchSizer.size(0, 30, GRILL)).isEqualTo(6);
    }

    @Test
    void pasDAlerteLoinDeLaRupture() {
        // 60 restants à 1/min : 60 min avant rupture, au-delà de 10 + 5
        assertThat(AlertPolicy.evaluate(60, 1.0, 0, GRILL, PARAMS)).isEmpty();
    }

    @Test
    void bientotDansLeDelaiPlusLaMarge() {
        var a = AlertPolicy.evaluate(15, 1.0, 0, GRILL, PARAMS).orElseThrow();
        assertThat(a.level()).isEqualTo(AlertLevel.SOON);
        assertThat(a.minutesUntilRupture()).isEqualTo(15.0);
        assertThat(a.suggestedBatch()).isEqualTo(30);
    }

    @Test
    void urgentSiLeLotArriveraitTropTard() {
        assertThat(AlertPolicy.evaluate(10, 1.0, 0, GRILL, PARAMS).orElseThrow().level()).isEqualTo(AlertLevel.URGENT);
    }

    @Test
    void memeStockMemeAlerteSeulementSiLeRythmeMonte() {
        assertThat(AlertPolicy.evaluate(20, 0.5, 0, GRILL, PARAMS)).isEmpty();            // 40 min
        assertThat(AlertPolicy.evaluate(20, 1.5, 0, GRILL, PARAMS)).isPresent();          // 13 min
    }

    @Test
    void epuiseSansLotEnCours() {
        assertThat(AlertPolicy.evaluate(0, 1.0, 0, GRILL, PARAMS).orElseThrow().level()).isEqualTo(AlertLevel.OUT);
    }

    @Test
    void unLotEnCoursQuiCouvreLeBesoinEvitePasDeSecondeAlerte() {
        assertThat(AlertPolicy.evaluate(0, 1.0, 30, GRILL, PARAMS)).isEmpty();
        assertThat(AlertPolicy.evaluate(5, 1.0, 30, GRILL, PARAMS)).isEmpty();
    }

    @Test
    void unLotEnCoursInsuffisantLaisseAlerter() {
        assertThat(AlertPolicy.evaluate(5, 1.0, 6, GRILL, PARAMS)).isPresent();
    }
}
