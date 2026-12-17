package com.sahtek.simulator;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Rapport de métriques (FR-23) : résultats moyens sur plusieurs graines, avec la configuration qui les produit. */
public record Report(String notice, long firstSeed, int runs, Scenario scenario, List<ModeSummary> modes,
                     Comparison engineVsBaseline, List<Metrics> firstSeedDetail) {

    public static final String NOTICE =
            "Données simulées. Ces chiffres viennent du simulateur avec la graine et la configuration ci-dessous ; "
                    + "volume de commandes, popularité et réactivité de la cuisine sont des hypothèses.";

    public record ModeSummary(Mode mode, double demanded, double sold, double unmet, double unmetRate,
                              double ruptureEvents, double ruptureMinutes, double batches, double produced,
                              double surplusAtEnd) {}

    /** Comparaison appariée : pour chaque graine, le moteur contre la baseline sur la même demande. */
    public record Comparison(int seedsEngineBetter, int seedsEqual, int seedsEngineWorse) {}

    public static Report build(Scenario scenario, long firstSeed, int runs) {
        Map<Mode, List<Metrics>> byMode = new EnumMap<>(Mode.class);
        for (Mode mode : Mode.values()) {
            List<Metrics> list = new ArrayList<>();
            for (int i = 0; i < runs; i++) {
                list.add(Simulation.run(scenario, mode, firstSeed + i));
            }
            byMode.put(mode, list);
        }
        List<ModeSummary> summaries = byMode.entrySet().stream().map(e -> summarize(e.getKey(), e.getValue())).toList();

        int better = 0, equal = 0, worse = 0;
        for (int i = 0; i < runs; i++) {
            int base = byMode.get(Mode.BASELINE).get(i).unmet();
            int eng = byMode.get(Mode.ENGINE).get(i).unmet();
            if (eng < base) better++;
            else if (eng == base) equal++;
            else worse++;
        }
        List<Metrics> detail = byMode.values().stream().map(l -> l.get(0)).collect(Collectors.toList());
        return new Report(NOTICE, firstSeed, runs, scenario, summaries, new Comparison(better, equal, worse), detail);
    }

    private static ModeSummary summarize(Mode mode, List<Metrics> list) {
        double demanded = mean(list, Metrics::demanded);
        double unmet = mean(list, Metrics::unmet);
        return new ModeSummary(mode, demanded, mean(list, Metrics::sold), unmet,
                demanded == 0 ? 0 : unmet / demanded, mean(list, Metrics::ruptureEvents),
                mean(list, Metrics::ruptureMinutes), mean(list, Metrics::batches), mean(list, Metrics::produced),
                mean(list, Metrics::surplusAtEnd));
    }

    private static double mean(List<Metrics> list, java.util.function.ToIntFunction<Metrics> f) {
        return list.stream().mapToInt(f).average().orElse(0);
    }
}
