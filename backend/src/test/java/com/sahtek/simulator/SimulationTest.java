package com.sahtek.simulator;

import static org.assertj.core.api.Assertions.assertThat;

import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.recommendation.AssistantParams;
import org.junit.jupiter.api.Test;

class SimulationTest {

    private final Scenario scenario = ScenarioLoader.fromClasspath("application.yml");

    @Test
    void laConfigurationEstLueSansBaseDeDonnees() {
        assertThat(scenario.catalog().catalog()).extracting(CatalogProperties.PortionConfig::id)
                .hasSize(34).contains("escalope", "boulgour", "mechouia");
        assertThat(scenario.engine().rateWindowMinutes()).isEqualTo(30);
        assertThat(scenario.simulator().popularity()).containsKeys("escalope", "boulgour", "mechouia");
    }

    @Test
    void memeGraineMemeConfigMemesResultats() {
        for (Mode mode : Mode.values()) {
            assertThat(Simulation.run(scenario, mode, 7)).isEqualTo(Simulation.run(scenario, mode, 7));
        }
        assertThat(Report.build(scenario, 7, 5)).isEqualTo(Report.build(scenario, 7, 5));
        assertThat(ReportWriter.toJson(Report.build(scenario, 7, 3))).isEqualTo(ReportWriter.toJson(Report.build(scenario, 7, 3)));
    }

    @Test
    void desGrainesDifferentesDonnentDesDemandesDifferentes() {
        assertThat(Simulation.run(scenario, Mode.BASELINE, 1).demanded())
                .isNotEqualTo(Simulation.run(scenario, Mode.BASELINE, 2).demanded());
    }

    @Test
    void lesDeuxModesVoientLaMemeDemande() {
        // La demande ne dépend que de la graine : la comparaison entre modes est apparié.
        for (long seed = 1; seed <= 10; seed++) {
            assertThat(Simulation.run(scenario, Mode.ENGINE, seed).demanded())
                    .isEqualTo(Simulation.run(scenario, Mode.BASELINE, seed).demanded());
        }
    }

    @Test
    void comptabiliteCoherente() {
        for (Mode mode : Mode.values()) {
            for (long seed = 1; seed <= 10; seed++) {
                Metrics m = Simulation.run(scenario, mode, seed);
                assertThat(m.sold() + m.unmet()).isEqualTo(m.demanded());
                assertThat(m.ruptureEvents()).isLessThanOrEqualTo(m.ruptureMinutes());
                assertThat(m.surplusAtEnd()).isGreaterThanOrEqualTo(0);
                assertThat(m.produced()).isGreaterThanOrEqualTo(m.batches());
            }
        }
    }

    @Test
    void sansDemandeAucunLotAucuneRupture() {
        var quiet = new SimulatorProperties(scenario.simulator().serviceStart(), 120, 0, 0, 30, 60, 3, 2,
                scenario.simulator().popularity(), 1, 1, java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), 0, java.util.List.of());
        var s = new Scenario(scenario.catalog(), scenario.engine(), scenario.trend(), scenario.assistant(), quiet, scenario.quality());
        for (Mode mode : Mode.values()) {
            Metrics m = Simulation.run(s, mode, 1);
            assertThat(m.demanded()).isZero();
            assertThat(m.batches()).isZero();
            assertThat(m.unmet()).isZero();
            assertThat(m.ruptureMinutes()).isZero();
        }
    }

    @Test
    void sansEcartAcceptableLAssistantEstLeMoteurTendance() {
        // Seuil infini : la règle ne bascule jamais, donc l'assistant décide comme le moteur « profil + tendance ».
        var never = new Scenario(scenario.catalog(), scenario.engine(), scenario.trend(),
                new AssistantParams(Double.MAX_VALUE), scenario.simulator(), scenario.quality());
        for (long seed = 1; seed <= 5; seed++) {
            assertThat(Simulation.run(never, Mode.ENGINE_ASSISTANT, seed))
                    .usingRecursiveComparison().ignoringFields("mode")
                    .isEqualTo(Simulation.run(scenario, Mode.ENGINE_TREND, seed));
        }
    }

    @Test
    void lePoissonRespecteSaMoyenne() {
        var random = new java.util.Random(3);
        double total = 0;
        int n = 20000;
        for (int i = 0; i < n; i++) total += Simulation.poisson(random, 0.8);
        assertThat(total / n).isBetween(0.77, 0.83);
        assertThat(Simulation.poisson(random, 0)).isZero();
    }

    @Test
    void leRapportDitQueLesDonneesSontSimulees() {
        Report report = Report.build(scenario, 42, 3);
        assertThat(ReportWriter.toMarkdown(report)).contains("Données simulées").contains("42").contains("application.yml");
        assertThat(ReportWriter.toJson(report)).contains("Données simulées").contains("\"firstSeed\"");
    }

    private Scenario withGrill(int limit, int quality) {
        var sim = scenario.simulator();
        var props = new SimulatorProperties(sim.serviceStart(), sim.durationMinutes(), sim.baseOrdersPerHour(),
                sim.rushOrdersPerHour(), sim.rushStartMinute(), sim.rushEndMinute(), sim.itemsPerOrder(),
                sim.kitchenReactionMinutes(), sim.popularity(), sim.seed(), sim.runs(), sim.robustnessProfileScales(),
                sim.sensitivityWindows(), sim.sensitivityMargins(), sim.sensitivityMinWindows(),
                sim.sensitivityDivergenceRatios(), sim.grillPortions(), limit, sim.sensitivityGrillLimits());
        return new Scenario(scenario.catalog(), scenario.engine(), scenario.trend(), scenario.assistant(), props,
                new ShowcaseQuality(quality, java.util.Map.of()));
    }

    @Test
    void sansLimiteLeGrillNAttendPersonne() {
        for (Mode mode : Mode.values()) {
            Metrics m = Simulation.run(withGrill(0, 120), mode, 3);
            assertThat(m.grillWaitMinutes()).isZero();
            assertThat(m.delayedBatches()).isZero();
        }
    }

    @Test
    void uneLimiteFaitAttendreDesLotsEtNeGuerisPasLesRuptures() {
        int waited = 0;
        for (long seed = 1; seed <= 10; seed++) {
            Metrics free = Simulation.run(withGrill(0, 120), Mode.ENGINE, seed);
            Metrics tight = Simulation.run(withGrill(1, 120), Mode.ENGINE, seed);
            assertThat(tight.demanded()).isEqualTo(free.demanded());
            assertThat(tight.delayedBatches()).isLessThanOrEqualTo(tight.batches());
            assertThat(tight.maxGrillWait()).isLessThanOrEqualTo(tight.grillWaitMinutes());
            waited += tight.grillWaitMinutes();
        }
        assertThat(waited).isPositive();
    }

    @Test
    void lesPortionsJeteesNeSeVendentPlus() {
        // Durée de qualité très longue : rien n'est jeté en cours de service. Très courte : on jette, on vend moins.
        Metrics longue = Simulation.run(withGrill(0, 100_000), Mode.ENGINE, 5);
        Metrics courte = Simulation.run(withGrill(0, 20), Mode.ENGINE, 5);
        assertThat(longue.wasteExpired()).isZero();
        assertThat(courte.wasteExpired()).isPositive();
        assertThat(longue.wasted()).isEqualTo(longue.leftoverAtEnd());
        assertThat(courte.sold() + courte.unmet()).isEqualTo(courte.demanded());
    }
}
