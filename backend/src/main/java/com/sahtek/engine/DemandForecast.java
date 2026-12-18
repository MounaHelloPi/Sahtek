package com.sahtek.engine;

/** La formule de la demande attendue sur l'horizon : isolée ici pour pouvoir la remplacer sans toucher au reste. */
public interface DemandForecast {
    /**
     * @param speed          vitesse de vente de départ, en portions par minute
     * @param slope          pente de la vitesse, en portions par minute et par minute
     * @param horizonMinutes horizon T, en minutes
     * @return portions attendues sur l'horizon, jamais négatif
     */
    double expectedDemand(double speed, double slope, int horizonMinutes);
}
