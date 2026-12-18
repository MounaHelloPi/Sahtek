package com.sahtek.engine;

import java.util.Map;

/**
 * Paramètres d'une portion pour la politique tendance : délai de cuisson, stock minimum à garder et profil
 * horaire (heure locale → portions par minute attendues). Une heure absente du profil = pas de base connue.
 */
public record TrendPortion(int productionDelayMinutes, int minStock, Map<Integer, Double> hourlyProfile) {
    public TrendPortion {
        if (productionDelayMinutes < 0 || minStock < 0) {
            throw new IllegalArgumentException("Paramètres de portion invalides");
        }
        hourlyProfile = hourlyProfile == null ? Map.of() : Map.copyOf(hourlyProfile);
    }
}
