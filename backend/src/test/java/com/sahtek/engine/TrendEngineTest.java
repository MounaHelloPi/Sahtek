package com.sahtek.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TrendEngineTest {

    // 12:00 à Tunis (UTC+1 en hiver) = 11:00 UTC
    private static final Instant NOW = Instant.parse("2027-01-04T11:00:00Z");
    private static final Instant LONG_AGO = NOW.minusSeconds(6 * 3600);

    private static final TrendParams PARAMS = new TrendParams("Africa/Tunis", 5, 30, 0.5, 1.0, 2,
            List.of(4, 6, 8, 12), 4, 12, 1.0);
    // cuisson 10 min => T = 15 ; stock minimum 4 ; profil de 12 h : 1 portion/min
    private static final TrendPortion ESCALOPE = new TrendPortion(10, 4, Map.of(12, 1.0));

    private static TrendLaunchPolicy policy(TrendParams params) {
        return new TrendLaunchPolicy(params, Map.of("escalope", ESCALOPE), new LinearTrendDemand(params.slopeWeight()));
    }

    /** {@code perMinute} portions par minute pendant les {@code minutes} dernières minutes. */
    private static List<Sale> steady(double perMinute, int minutes) {
        List<Sale> sales = new ArrayList<>();
        for (int m = 0; m < minutes; m++) {
            sales.add(new Sale(NOW.minusSeconds(m * 60L), (int) perMinute));
        }
        return sales;
    }

    private static LaunchInput input(int ready, int inProgress, List<Sale> sales) {
        return new LaunchInput("escalope", ready, inProgress, sales, NOW, LONG_AGO);
    }

    // --- formule ---

    @Test
    void demandeEstLaVitesseMoyenneSurLHorizon() {
        var f = new LinearTrendDemand(1.0);
        assertThat(f.expectedDemand(1.0, 0, 15)).isEqualTo(15.0);
        assertThat(f.expectedDemand(1.0, 0.1, 10)).isCloseTo((1.0 + 0.1 * 5) * 10, within(1e-9)); // (v + pente × T/2) × T
    }

    @Test
    void demandeJamaisNegativeEtPenteAtténuable() {
        assertThat(new LinearTrendDemand(1.0).expectedDemand(0.1, -0.5, 10)).isZero();
        assertThat(new LinearTrendDemand(0).expectedDemand(1.0, 0.5, 10)).isEqualTo(10.0);
        assertThat(new LinearTrendDemand(0.5).expectedDemand(1.0, 0.2, 10)).isCloseTo((1.0 + 0.5 * 0.2 * 5) * 10, within(1e-9));
    }

    // --- tendance observée ---

    @Test
    void ventesRegulieresDonnentUnePenteNulle() {
        var t = SalesTrend.estimate(steady(1, 60), NOW, LONG_AGO, 30);
        assertThat(t.speed()).isCloseTo(1.0, within(0.05));
        assertThat(t.slope()).isCloseTo(0.0, within(0.01));
    }

    @Test
    void ventesQuiMontentDonnentUnePentePositive() {
        List<Sale> sales = new ArrayList<>(steady(1, 15));          // 15 dernières minutes : 1/min
        for (int m = 15; m < 30; m++) {
            sales.add(new Sale(NOW.minusSeconds(m * 60L), m % 2));  // 15 minutes d'avant : ~0,5/min
        }
        var t = SalesTrend.estimate(sales, NOW, LONG_AGO, 30);
        assertThat(t.slope()).isGreaterThan(0.01);
    }

    @Test
    void debutDeServicePasDePenteFantome() {
        // L'observation commence il y a 10 min : fenêtre de 30 min pas pleine, pente 0, vitesse sur 10 min.
        var t = SalesTrend.estimate(steady(1, 10), NOW, NOW.minusSeconds(10 * 60), 30);
        assertThat(t.slope()).isZero();
        assertThat(t.speed()).isCloseTo(1.0, within(0.01));
    }

    // --- politique ---

    @Test
    void pasDeLancementQuandLeStockPrevuResteAuDessusDuMinimum() {
        // vitesse observée 1/min, profil 1/min : demande 15 ; 30 prêts => 15 prévus >= 4
        assertThat(policy(PARAMS).decide(input(30, 0, steady(1, 60)))).isEmpty();
    }

    @Test
    void lancementQuandLeStockPrevuPasseSousLeMinimum() {
        // 12 prêts, demande 15 => prévu -3 ; manque 7 => palier 8
        var launch = policy(PARAMS).decide(input(12, 0, steady(1, 60))).orElseThrow();
        assertThat(launch.quantity()).isEqualTo(8);
        assertThat(launch.level()).isEqualTo(AlertLevel.SOON); // rupture dans 12 min > cuisson 10 min
    }

    @Test
    void urgentSiLeLotArriveraitApresLaRupture() {
        var launch = policy(PARAMS).decide(input(6, 0, steady(1, 60))).orElseThrow();
        assertThat(launch.level()).isEqualTo(AlertLevel.URGENT);
        assertThat(launch.quantity()).isEqualTo(12); // manque 4 - (6-15) = 13 > plus grand palier
    }

    @Test
    void epuiseEstSignale() {
        assertThat(policy(PARAMS).decide(input(0, 0, steady(1, 60))).orElseThrow().level()).isEqualTo(AlertLevel.OUT);
    }

    @Test
    void lotArrondiAuPalierLePlusProche() {
        // demande 15 ; prêts 14 => prévu -1 ; manque 5 => palier 6
        assertThat(policy(PARAMS).decide(input(14, 0, steady(1, 60))).orElseThrow().quantity()).isEqualTo(6);
        // prêts 15 => prévu 0 ; manque 4 => palier 4
        assertThat(policy(PARAMS).decide(input(15, 0, steady(1, 60))).orElseThrow().quantity()).isEqualTo(4);
    }

    @Test
    void zoneNeutreEvitePlusieursLotsQuandUnLotEstEnRoute() {
        // prévu = 15 + 0 - 15 = 0 : manque 4 ; un lot est en route => dans la zone neutre (2) ? 0 >= 4-2 est faux
        assertThat(policy(PARAMS).decide(input(15, 6, steady(1, 60)))).isEmpty();   // prévu 6 >= 4
        // prévu = 13 + 1 - 15 = -1 : manque 5 > zone neutre => on relance
        assertThat(policy(PARAMS).decide(input(13, 1, steady(1, 60)))).isPresent();
        // prévu = 15 + 2 - 15 = 2 : sous le minimum (4) mais dans la zone neutre (>= 2) => on ne relance pas
        assertThat(policy(PARAMS).decide(input(15, 2, steady(1, 60)))).isEmpty();
        // mêmes chiffres sans lot en route : on lance
        assertThat(policy(PARAMS).decide(input(17, 0, steady(1, 60)))).isPresent();
    }

    @Test
    void leProfilDonneLaBaseQuandIlNYAPasEncoreDeVentes() {
        // aucune vente, profil 1/min, poids observé 0,5 => vitesse 0,5 ; demande 7,5 ; 10 prêts => prévu 2,5 < 4
        var launch = policy(PARAMS).decide(input(10, 0, List.of()));
        assertThat(launch).isPresent();
        assertThat(launch.get().quantity()).isEqualTo(4);
    }

    @Test
    void sansProfilPourCetteHeureLObserveSeulCompte() {
        var autreHeure = new TrendPortion(10, 4, Map.of(3, 5.0));
        var p = new TrendLaunchPolicy(PARAMS, Map.of("escalope", autreHeure), new LinearTrendDemand(1.0));
        assertThat(p.decide(input(30, 0, List.of()))).isEmpty(); // vitesse observée 0 => aucune demande
    }

    @Test
    void profilFaussePeutEtreMisALEchelle() {
        var moitie = PARAMS.withProfileScale(0.5);
        // prêts 10 sans ventes : profil ×0,5 => base 0,5, vitesse 0,25 ; demande 3,75 ; prévu 6,25 >= 4 : pas de lot
        assertThat(policy(moitie).decide(input(10, 0, List.of()))).isEmpty();
    }

    @Test
    void politiqueInconnueRefusee() {
        assertThatThrownBy(() -> policy(PARAMS).decide(new LaunchInput("licorne", 1, 0, List.of(), NOW, LONG_AGO)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // --- paramètres ---

    @Test
    void paramsRefusentLesValeursIncoherentes() {
        assertThatThrownBy(() -> new TrendParams("Africa/Tunis", 5, 30, 1.5, 1, 2, List.of(4), 4, 12, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TrendParams("Africa/Tunis", 5, 30, 0.5, 1, 2, List.of(20), 4, 12, 1))
                .isInstanceOf(IllegalArgumentException.class); // aucun palier entre min et max
        assertThatThrownBy(() -> new TrendParams("Nulle/Part", 5, 30, 0.5, 1, 2, List.of(4), 4, 12, 1))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void paliersTriesEtBornes() {
        var p = new TrendParams("Africa/Tunis", 5, 30, 0.5, 1, 2, List.of(12, 2, 6, 6, 40, 4), 4, 12, 1);
        assertThat(p.batchSteps()).containsExactly(4, 6, 12);
    }

    @Test
    void laPolitiqueRythmeRestePossibleDerriereLaMemeInterface() {
        LaunchPolicy rate = new RateLaunchPolicy(new EngineParams(30, 30, 5, 30), Map.of("escalope", new PortionParams(10, 6, 48)));
        var launch = rate.decide(input(10, 0, steady(1, 60))).orElseThrow();
        assertThat(launch.level()).isEqualTo(AlertLevel.URGENT);
        assertThat(launch.quantity()).isEqualTo(30);
    }
}
