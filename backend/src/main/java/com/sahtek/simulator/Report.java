package com.sahtek.simulator;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** Rapport de métriques (FR-23) : résultats moyens sur plusieurs graines, avec la configuration qui les produit. */
public record Report(String notice, long firstSeed, int runs, Scenario scenario, List<VariantSummary> variants,
                     List<Comparison> comparisons, List<SensitivityRow> windowMarginGrid,
                     List<SensitivityRow> warmupFloor, DivergenceSweep divergence,
                     List<GrillRow> grillSweep) {

    public static final String NOTICE =
            "Données simulées. Ces chiffres viennent du simulateur avec la graine et la configuration ci-dessous ; "
                    + "volume de commandes, popularité, profils horaires et réactivité de la cuisine sont des hypothèses.";

    /** Une variante comparée : un libellé, un mode et le scénario (profil éventuellement faussé) qu'elle utilise. */
    record Variant(String label, Mode mode, Scenario scenario) {}

    public record VariantSummary(String label, Mode mode, double demanded, double sold, double unmet,
                                 double unmetRate, double ruptureEvents, double ruptureMinutes, double batches,
                                 double produced, double surplusAtEnd, double averageStock, double wasteExpired,
                                 double leftoverAtEnd, double grillWaitPerBatch, double delayedBatches,
                                 double maxGrillWait) {}

    /** Une politique avec une limite de lots simultanés au grill (0 = illimité) : manquées, gaspillage, attente. */
    public record GrillRow(int limit, String label, Mode mode, double unmet, double unmetRate, double ruptureMinutes,
                           double wasteExpired, double leftoverAtEnd, double batches, double delayedBatches,
                           double grillWaitPerBatch, double maxGrillWait) {}

    /** Résultat moyen de la politique « rythme » pour un jeu de paramètres (sensibilité). */
    public record SensitivityRow(int windowMinutes, int minWindowMinutes, int marginMinutes, double unmet,
                                 double unmetRate, double ruptureMinutes, double batches, double averageStock,
                                 double surplusAtEnd) {}

    /**
     * Balayage du seuil d'écart de l'assistant. {@code profileScales} : 1.0 (profil juste) puis les facteurs
     * de robustesse. {@code trendUnmet} : portions manquées moyennes de la politique tendance sans règle, par
     * facteur. Chaque {@link DivergenceRow} donne les portions manquées moyennes de l'assistant par facteur.
     */
    public record DivergenceSweep(List<Double> profileScales, List<Double> trendUnmet, List<DivergenceRow> rows) {}

    public record DivergenceRow(double divergenceRatio, List<Double> unmet) {}

    /** Comparaison appariée sur les portions manquées : même demande pour chaque graine. */
    public record Comparison(String label, String versus, int seedsBetter, int seedsEqual, int seedsWorse) {}

    public static Report build(Scenario scenario, long firstSeed, int runs) {
        List<Variant> variants = new ArrayList<>();
        variants.add(new Variant("Baseline : alerte à N restantes", Mode.BASELINE, scenario));
        variants.add(new Variant("Moteur actuel : rythme récent", Mode.ENGINE, scenario));
        variants.add(new Variant("Moteur profil horaire + tendance", Mode.ENGINE_TREND, scenario));
        variants.add(new Variant("Moteur + assistant à règles", Mode.ENGINE_ASSISTANT, scenario));
        for (double scale : scenario.simulator().robustnessProfileScales()) {
            var faussé = new Scenario(scenario.catalog(), scenario.engine(), scenario.trend().withProfileScale(scale),
                    scenario.assistant(), scenario.simulator(), scenario.quality());
            variants.add(new Variant(String.format(java.util.Locale.ROOT,
                    "Profil + tendance, profil faussé × %.1f", scale), Mode.ENGINE_TREND, faussé));
            variants.add(new Variant(String.format(java.util.Locale.ROOT,
                    "Assistant à règles, profil faussé × %.1f", scale), Mode.ENGINE_ASSISTANT, faussé));
        }

        List<List<Metrics>> results = new ArrayList<>();
        for (Variant v : variants) {
            List<Metrics> list = new ArrayList<>();
            for (int i = 0; i < runs; i++) {
                list.add(Simulation.run(v.scenario(), v.mode(), firstSeed + i));
            }
            results.add(list);
        }
        List<VariantSummary> summaries = new ArrayList<>();
        for (int i = 0; i < variants.size(); i++) {
            summaries.add(summarize(variants.get(i), results.get(i)));
        }
        List<Comparison> comparisons = List.of(
                compare(variants, results, 1, 0),
                compare(variants, results, 2, 0),
                compare(variants, results, 2, 1),
                compare(variants, results, 3, 2),
                // Variantes « profil faussé » : l'assistant suit l'ordre trend, assistant pour chaque facteur.
                compare(variants, results, 5, 4),
                compare(variants, results, 7, 6));
        var sim = scenario.simulator();
        var base = scenario.engine();
        List<SensitivityRow> grid = new ArrayList<>();
        for (int window : sim.sensitivityWindows()) {
            for (int margin : sim.sensitivityMargins()) {
                grid.add(sensitivity(scenario, base.with(window, base.rateMinWindowMinutes(), margin), firstSeed, runs));
            }
        }
        List<SensitivityRow> warmup = new ArrayList<>();
        for (int floor : sim.sensitivityMinWindows()) {
            warmup.add(sensitivity(scenario, base.with(base.rateWindowMinutes(), floor, base.safetyMarginMinutes()),
                    firstSeed, runs));
        }
        return new Report(NOTICE, firstSeed, runs, scenario, summaries, comparisons, grid, warmup,
                divergence(scenario, firstSeed, runs), grillSweep(scenario, firstSeed, runs));
    }

    /** Balayage de la limite de lots simultanés au grill, pour trois politiques (mêmes graines, même demande). */
    private static List<GrillRow> grillSweep(Scenario scenario, long firstSeed, int runs) {
        var sim = scenario.simulator();
        List<GrillRow> rows = new ArrayList<>();
        for (int limit : sim.sensitivityGrillLimits()) {
            var limited = new SimulatorProperties(sim.serviceStart(), sim.durationMinutes(), sim.baseOrdersPerHour(),
                    sim.rushOrdersPerHour(), sim.rushStartMinute(), sim.rushEndMinute(), sim.itemsPerOrder(),
                    sim.kitchenReactionMinutes(), sim.popularity(), sim.seed(), sim.runs(),
                    sim.robustnessProfileScales(), sim.sensitivityWindows(), sim.sensitivityMargins(),
                    sim.sensitivityMinWindows(), sim.sensitivityDivergenceRatios(), sim.grillPortions(), limit,
                    sim.sensitivityGrillLimits());
            var s = new Scenario(scenario.catalog(), scenario.engine(), scenario.trend(), scenario.assistant(), limited,
                    scenario.quality());
            for (Mode mode : List.of(Mode.BASELINE, Mode.ENGINE, Mode.ENGINE_TREND)) {
                List<Metrics> list = new ArrayList<>();
                for (int i = 0; i < runs; i++) {
                    list.add(Simulation.run(s, mode, firstSeed + i));
                }
                double demanded = mean(list, Metrics::demanded);
                double unmet = mean(list, Metrics::unmet);
                double batches = mean(list, Metrics::batches);
                rows.add(new GrillRow(limit, label(mode), mode, unmet, demanded == 0 ? 0 : unmet / demanded,
                        mean(list, Metrics::ruptureMinutes), mean(list, Metrics::wasteExpired),
                        mean(list, Metrics::leftoverAtEnd), batches, mean(list, Metrics::delayedBatches),
                        batches == 0 ? 0 : mean(list, Metrics::grillWaitMinutes) / batches,
                        mean(list, Metrics::maxGrillWait)));
            }
        }
        return rows;
    }

    private static String label(Mode mode) {
        return switch (mode) {
            case BASELINE -> "Baseline : alerte à N restantes";
            case ENGINE -> "Moteur actuel : rythme récent";
            case ENGINE_TREND -> "Moteur profil horaire + tendance";
            case ENGINE_ASSISTANT -> "Moteur + assistant à règles";
        };
    }

    /** Pour chaque facteur de profil (juste, puis robustesse) et chaque seuil : portions manquées moyennes. */
    private static DivergenceSweep divergence(Scenario scenario, long firstSeed, int runs) {
        List<Double> scales = new ArrayList<>();
        scales.add(1.0);
        scenario.simulator().robustnessProfileScales().forEach(scales::add);
        List<Double> trendUnmet = new ArrayList<>();
        for (double scale : scales) {
            var s = new Scenario(scenario.catalog(), scenario.engine(), scenario.trend().withProfileScale(scale),
                    scenario.assistant(), scenario.simulator(), scenario.quality());
            trendUnmet.add(meanUnmet(s, Mode.ENGINE_TREND, firstSeed, runs));
        }
        List<DivergenceRow> rows = new ArrayList<>();
        for (double ratio : scenario.simulator().sensitivityDivergenceRatios()) {
            List<Double> unmet = new ArrayList<>();
            for (double scale : scales) {
                var s = new Scenario(scenario.catalog(), scenario.engine(), scenario.trend().withProfileScale(scale),
                        new com.sahtek.recommendation.AssistantParams(ratio), scenario.simulator(), scenario.quality());
                unmet.add(meanUnmet(s, Mode.ENGINE_ASSISTANT, firstSeed, runs));
            }
            rows.add(new DivergenceRow(ratio, unmet));
        }
        return new DivergenceSweep(scales, trendUnmet, rows);
    }

    private static double meanUnmet(Scenario s, Mode mode, long firstSeed, int runs) {
        List<Metrics> list = new ArrayList<>();
        for (int i = 0; i < runs; i++) {
            list.add(Simulation.run(s, mode, firstSeed + i));
        }
        return mean(list, Metrics::unmet);
    }

    private static SensitivityRow sensitivity(Scenario scenario, com.sahtek.engine.EngineParams engine,
                                              long firstSeed, int runs) {
        var s = new Scenario(scenario.catalog(), engine, scenario.trend(), scenario.assistant(), scenario.simulator(), scenario.quality());
        List<Metrics> list = new ArrayList<>();
        for (int i = 0; i < runs; i++) {
            list.add(Simulation.run(s, Mode.ENGINE, firstSeed + i));
        }
        double demanded = mean(list, Metrics::demanded);
        double unmet = mean(list, Metrics::unmet);
        return new SensitivityRow(engine.rateWindowMinutes(), engine.rateMinWindowMinutes(), engine.safetyMarginMinutes(),
                unmet, demanded == 0 ? 0 : unmet / demanded, mean(list, Metrics::ruptureMinutes),
                mean(list, Metrics::batches), mean(list, Metrics::averageStock), mean(list, Metrics::surplusAtEnd));
    }

    private static Comparison compare(List<Variant> v, List<List<Metrics>> r, int a, int b) {
        int better = 0, equal = 0, worse = 0;
        for (int i = 0; i < r.get(a).size(); i++) {
            int x = r.get(a).get(i).unmet();
            int y = r.get(b).get(i).unmet();
            if (x < y) better++;
            else if (x == y) equal++;
            else worse++;
        }
        return new Comparison(v.get(a).label(), v.get(b).label(), better, equal, worse);
    }

    private static VariantSummary summarize(Variant v, List<Metrics> list) {
        double demanded = mean(list, Metrics::demanded);
        double unmet = mean(list, Metrics::unmet);
        return new VariantSummary(v.label(), v.mode(), demanded, mean(list, Metrics::sold), unmet,
                demanded == 0 ? 0 : unmet / demanded, mean(list, Metrics::ruptureEvents),
                mean(list, Metrics::ruptureMinutes), mean(list, Metrics::batches), mean(list, Metrics::produced),
                mean(list, Metrics::surplusAtEnd), mean(list, Metrics::averageStock), mean(list, Metrics::wasteExpired),
                mean(list, Metrics::leftoverAtEnd),
                mean(list, Metrics::batches) == 0 ? 0 : mean(list, Metrics::grillWaitMinutes) / mean(list, Metrics::batches),
                mean(list, Metrics::delayedBatches), mean(list, Metrics::maxGrillWait));
    }

    private static double mean(List<Metrics> list, ToDoubleFunction<Metrics> f) {
        return list.stream().mapToDouble(f).average().orElse(0);
    }
}
