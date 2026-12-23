package com.sahtek.simulator;

import java.time.Instant;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Scénario du simulateur. {@code grillPortions} : portions qui passent par le grill ; {@code grillMaxConcurrentBatches} :
 * nombre de lots que le grill cuit en même temps (0 = pas de limite, comportement d'origine) ; un lot qui trouve le
 * grill plein attend qu'une place se libère. {@code sensitivityGrillLimits} : limites balayées dans le rapport.
 * Toutes ces valeurs sont des HYPOTHÈSES simulées (SPEC § 11, § 12) : volume au
 * rush, popularité des portions, réactivité de la cuisine. Elles sont rapportées avec chaque résultat.
 */
@ConfigurationProperties(prefix = "sahtek.simulator")
public record SimulatorProperties(Instant serviceStart, int durationMinutes, double baseOrdersPerHour,
                                  double rushOrdersPerHour, int rushStartMinute, int rushEndMinute,
                                  int itemsPerOrder, int kitchenReactionMinutes, Map<String, Double> popularity,
                                  long seed, int runs, java.util.List<Double> robustnessProfileScales,
                                  java.util.List<Integer> sensitivityWindows, java.util.List<Integer> sensitivityMargins,
                                  java.util.List<Integer> sensitivityMinWindows,
                                  java.util.List<Double> sensitivityDivergenceRatios,
                                  java.util.List<String> grillPortions, int grillMaxConcurrentBatches,
                                  java.util.List<Integer> sensitivityGrillLimits) {

    /** Commandes par heure à la minute {@code minute} du service. */
    public double ordersPerHourAt(int minute) {
        return minute >= rushStartMinute && minute < rushEndMinute ? rushOrdersPerHour : baseOrdersPerHour;
    }
}
