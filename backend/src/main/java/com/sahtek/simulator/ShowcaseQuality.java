package com.sahtek.simulator;

import java.util.Map;

/**
 * Durée de qualité d'un bac en vitrine, lue dans {@code sahtek.kitchen} (la même configuration que la cuisine,
 * FR-10) : le simulateur ne dépend pas du module cuisine. Une portion plus ancienne que cette durée est jetée.
 */
public record ShowcaseQuality(int maxQualityMinutes, Map<String, Integer> qualityOverrides) {

    public int maxFor(String portionId) {
        if (qualityOverrides != null && qualityOverrides.containsKey(portionId)) {
            return qualityOverrides.get(portionId);
        }
        return maxQualityMinutes;
    }
}
